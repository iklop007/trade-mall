package com.trademall.user.interfaces.rest;

import com.trademall.api.user.dto.UserDTO;
import com.trademall.common.Result;
import com.trademall.common.web.UserContext;
import com.trademall.user.application.UserAppService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/user")
@RequiredArgsConstructor
public class UserController {

    private final UserAppService userAppService;

    @GetMapping("/me")
    public Result<UserDTO> me() {
        return Result.ok(userAppService.getUser(UserContext.getUserId()));
    }
}
