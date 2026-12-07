package com.brotherselectronics.orderregistration.identity.services;

import com.brotherselectronics.orderregistration.identity.UserDirectory;
import com.brotherselectronics.orderregistration.identity.domain.entities.SystemUser;
import com.brotherselectronics.orderregistration.identity.repositories.UserRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class UserDirectoryService implements UserDirectory {

    private final UserRepository userRepository;

    public UserDirectoryService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public boolean exists(String userId) {
        return this.userRepository.existsById(userId);
    }

    @Override
    public Optional<String> findIdByUsername(String username) {
        return userRepository.findByUsername(username).map(SystemUser::getId);
    }
}
