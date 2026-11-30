package com.brotherselectronics.orderregistration.identity.controllers;

import com.brotherselectronics.orderregistration.identity.controllers.docs.UserControllerSwagger;
import com.brotherselectronics.orderregistration.identity.dtos.CustomerSignUpRequestDTO;
import com.brotherselectronics.orderregistration.identity.dtos.SystemUserCreateRequestDTO;
import com.brotherselectronics.orderregistration.identity.dtos.SystemUserResponseDTO;
import com.brotherselectronics.orderregistration.identity.dtos.SystemUserUpdateRequestDTO;
import com.brotherselectronics.orderregistration.identity.services.SystemUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import jakarta.validation.Valid;

import java.util.List;

import static org.springframework.http.HttpStatus.CREATED;
import static org.springframework.http.HttpStatus.NO_CONTENT;
import static org.springframework.http.ResponseEntity.ok;
import static org.springframework.http.ResponseEntity.status;

@RestController
@RequestMapping("/users")
@RequiredArgsConstructor
public class UserController implements UserControllerSwagger {
    private final SystemUserService systemUserService;

    @GetMapping
    public ResponseEntity<List<SystemUserResponseDTO>> getUsers() {
        return ok(this.systemUserService.findAll());
    }

    @PostMapping("/login")
    public ResponseEntity<SystemUserResponseDTO> getUser() {
        return ok(this.systemUserService.getLoggedUser());
    }

    @PostMapping("/sign-up")
    public ResponseEntity<SystemUserResponseDTO> signUp(@Valid @RequestBody CustomerSignUpRequestDTO dto) {
        return status(CREATED).body(this.systemUserService.signUpCustomer(dto));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SystemUserResponseDTO> getUserById(@PathVariable String id) {
        return ok(this.systemUserService.findById(id));
    }

    @PostMapping
    public ResponseEntity<SystemUserResponseDTO> createUser(@Valid @RequestBody SystemUserCreateRequestDTO dto) {
        return status(CREATED).body(this.systemUserService.save(dto));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteUser(@PathVariable String id) {
        this.systemUserService.delete(id);
        return status(NO_CONTENT).build();
    }

    @PutMapping("/{id}")
    public ResponseEntity<SystemUserResponseDTO> updateUser(@Valid @RequestBody SystemUserUpdateRequestDTO dto,
                                                            @PathVariable String id) {
        return ok(this.systemUserService.update(dto, id));
    }
}