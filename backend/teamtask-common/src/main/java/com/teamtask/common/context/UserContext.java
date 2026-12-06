package com.teamtask.common.context;

import com.teamtask.common.exception.BusinessException;
import com.teamtask.common.result.ResultCode;

public final class UserContext {

    private static final ThreadLocal<LoginUser> USER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(LoginUser user) {
        USER.set(user);
    }

    public static LoginUser get() {
        return USER.get();
    }

    public static LoginUser require() {
        LoginUser user = USER.get();
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED);
        }
        return user;
    }

    public static Long userId() {
        return require().getUserId();
    }

    public static void clear() {
        USER.remove();
    }
}
