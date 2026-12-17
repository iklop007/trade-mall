package com.trademall.user.interfaces.rpc;

import com.trademall.api.user.UserRpcService;
import com.trademall.api.user.dto.UserDTO;
import com.trademall.user.application.UserAppService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;

@DubboService(version = "1.0.0")
@RequiredArgsConstructor
public class UserRpcProvider implements UserRpcService {

    private final UserAppService userAppService;

    @Override
    public UserDTO getUser(Long userId) {
        return userAppService.getUser(userId);
    }
}
