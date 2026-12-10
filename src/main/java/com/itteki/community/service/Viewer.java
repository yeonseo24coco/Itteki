package com.itteki.community.service;

import com.itteki.user.entity.Role;
import com.itteki.user.service.LoginUser;

/** 커뮤니티 요청자: 작성자 판별(mine)과 관리자 권한(숨김 글 열람·삭제) 확인용 */
public record Viewer(Long id, boolean admin) {

    public static Viewer of(LoginUser loginUser) {
        return new Viewer(loginUser.getId(), loginUser.getRole() == Role.ADMIN);
    }
}
