package com.devjose.lppupuseria_api.interfaces;

import com.devjose.lppupuseria_api.dto.auth.LoginRequest;
import com.devjose.lppupuseria_api.dto.auth.LoginResponse;

public interface IAuthService {
    LoginResponse login(LoginRequest request);
}
