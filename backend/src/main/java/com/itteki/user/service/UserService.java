package com.itteki.user.service;

import com.itteki.global.exception.BusinessException;
import com.itteki.global.exception.ErrorCode;
import com.itteki.user.dto.UserResponse;
import com.itteki.user.entity.User;
import com.itteki.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserService {

	private final UserRepository userRepository;

	public User getUser(Long userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));
	}

	public UserResponse getMe(Long userId) {
		return UserResponse.from(getUser(userId));
	}
}
