package com.trademall.api.user;

import com.trademall.api.user.dto.UserDTO;

/**
 * 用户中心 RPC
 */
public interface UserRpcService {

    UserDTO getUser(Long userId);
}
