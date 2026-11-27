package com.visamate.user.service;

import com.visamate.global.exception.BusinessException;
import com.visamate.global.exception.ErrorCode;
import com.visamate.global.security.JwtProperties;
import com.visamate.user.dto.AuthRequests.LoginRequest;
import com.visamate.user.dto.AuthRequests.SignupRequest;
import com.visamate.user.dto.UserResponse;
import com.visamate.user.entity.RefreshToken;
import com.visamate.user.entity.User;
import com.visamate.user.repository.RefreshTokenRepository;
import com.visamate.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

/**
 * 회원가입·로그인·토큰 재발급·로그아웃.
 * 리프레시 토큰은 쓸 때마다 회전하고, 이미 회전된 토큰이 다시 들어오면 탈취로 보고 그 회원의 토큰을 전부 폐기한다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

	private static final SecureRandom RANDOM = new SecureRandom();

	private final UserRepository userRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final PasswordEncoder passwordEncoder;
	private final AccessTokenIssuer accessTokenIssuer;
	private final JwtProperties jwtProperties;
	private final Clock clock;

	/** 존재하지 않는 이메일로 로그인할 때도 비밀번호 비교 시간을 비슷하게 맞추기 위한 더미 해시. */
	private String dummyHash;

	@Transactional
	public AuthResult signup(SignupRequest req) {
		String email = User.normalizeEmail(req.email());
		if (userRepository.existsByEmail(email)) {
			throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
		}
		User user;
		try {
			user = userRepository.saveAndFlush(
					User.signUp(email, passwordEncoder.encode(req.password()), req.nickname()));
		} catch (DataIntegrityViolationException e) {
			// 동시에 같은 이메일로 가입한 경우
			throw new BusinessException(ErrorCode.EMAIL_ALREADY_EXISTS);
		}
		return issueTokens(user);
	}

	@Transactional
	public AuthResult login(LoginRequest req) {
		User user = userRepository.findByEmail(User.normalizeEmail(req.email())).orElse(null);
		if (user == null) {
			passwordEncoder.matches(req.password(), dummyHash());
			throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
		}
		if (!passwordEncoder.matches(req.password(), user.getPasswordHash())) {
			throw new BusinessException(ErrorCode.INVALID_CREDENTIALS);
		}
		return issueTokens(user);
	}

	/** 재사용 감지 시 전체 폐기가 롤백되지 않도록 BusinessException에도 커밋한다. */
	@Transactional(noRollbackFor = BusinessException.class)
	public AuthResult refresh(String rawRefreshToken) {
		if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
			throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
		}
		LocalDateTime now = LocalDateTime.now(clock);
		RefreshToken token = refreshTokenRepository.findByTokenHashWithUser(hash(rawRefreshToken))
				.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN));

		if (token.isRevoked()) {
			refreshTokenRepository.revokeAllActiveByUserId(token.getUser().getId(), now);
			throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
		}
		if (token.isExpired(now)) {
			throw new BusinessException(ErrorCode.INVALID_REFRESH_TOKEN);
		}
		token.revoke(now);
		return issueTokens(token.getUser());
	}

	/** 로그아웃은 멱등: 모르는 토큰이거나 이미 폐기된 토큰이어도 성공으로 본다. */
	@Transactional
	public void logout(String rawRefreshToken) {
		if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
			return;
		}
		refreshTokenRepository.findByTokenHashWithUser(hash(rawRefreshToken))
				.ifPresent(t -> t.revoke(LocalDateTime.now(clock)));
	}

	private AuthResult issueTokens(User user) {
		String raw = newRefreshTokenValue();
		Duration refreshTtl = jwtProperties.refreshTokenTtl();
		refreshTokenRepository.save(new RefreshToken(user, hash(raw), LocalDateTime.now(clock).plus(refreshTtl)));
		return new AuthResult(
				accessTokenIssuer.issue(user),
				accessTokenIssuer.ttlSeconds(),
				raw,
				refreshTtl,
				UserResponse.from(user));
	}

	private String dummyHash() {
		if (dummyHash == null) {
			dummyHash = passwordEncoder.encode("dummy-password-for-timing");
		}
		return dummyHash;
	}

	private static String newRefreshTokenValue() {
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
	}

	static String hash(String raw) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	public record AuthResult(
			String accessToken,
			long accessTokenExpiresIn,
			String refreshToken,
			Duration refreshTokenTtl,
			UserResponse user
	) {
	}
}
