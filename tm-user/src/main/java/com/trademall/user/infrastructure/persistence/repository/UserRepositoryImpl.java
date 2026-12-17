package com.trademall.user.infrastructure.persistence.repository;

import com.trademall.user.domain.User;
import com.trademall.user.domain.UserRepository;
import com.trademall.user.infrastructure.persistence.mapper.UserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class UserRepositoryImpl implements UserRepository {

    private final UserMapper userMapper;

    @Override
    public User findById(Long id) {
        return userMapper.selectById(id);
    }
}
