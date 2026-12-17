package com.trademall.user.application;

import com.trademall.api.user.dto.UserDTO;
import com.trademall.user.domain.User;
import com.trademall.user.domain.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class UserAppService {

    private final UserRepository userRepository;

    public UserDTO getUser(Long userId) {
        User user = userRepository.findById(userId);
        if (user == null) {
            return null;
        }
        UserDTO dto = new UserDTO();
        dto.setId(user.getId());
        dto.setNickname(user.getNickname());
        dto.setPhone(user.getPhone());
        dto.setCreatedAt(user.getCreatedAt());
        return dto;
    }
}
