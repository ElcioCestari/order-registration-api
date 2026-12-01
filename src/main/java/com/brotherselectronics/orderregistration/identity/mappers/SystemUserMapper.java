package com.brotherselectronics.orderregistration.identity.mappers;

import com.brotherselectronics.orderregistration.identity.Role;
import com.brotherselectronics.orderregistration.identity.domain.entities.SystemUser;
import com.brotherselectronics.orderregistration.identity.dtos.SystemUserCreateRequestDTO;
import com.brotherselectronics.orderregistration.identity.dtos.SystemUserRequestDTO;
import com.brotherselectronics.orderregistration.identity.dtos.SystemUserResponseDTO;
import com.brotherselectronics.orderregistration.identity.dtos.SystemUserUpdateRequestDTO;
import com.brotherselectronics.orderregistration.identity.security.RoleAuthorities;
import lombok.NonNull;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static java.util.stream.Collectors.toSet;

@Mapper(componentModel = "spring")
public interface SystemUserMapper {

    default SystemUserResponseDTO toDtoResponse(@NonNull SystemUser entity) {
        return SystemUserResponseDTO.builder()
                .username(entity.getUsername())
                .name(entity.getName())
                .email(entity.getEmail())
                .id(entity.getId())
                .credentialsNonExpired(entity.isCredentialsNonExpired())
                .accountNonExpired(entity.isAccountNonExpired())
                .accountNonLocked(entity.isAccountNonLocked())
                .authorities(new HashSet<>(
                        entity.getAuthorities()
                                .stream()
                                .map(SimpleGrantedAuthority::getAuthority)
                                .collect(toSet())))
                .enabled(entity.isEnabled())
                .build();
    }

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "name", ignore = true)
    @Mapping(target = "email", ignore = true)
    SystemUser toEntity(SystemUserRequestDTO dtoRequest);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "name", ignore = true)
    @Mapping(target = "email", ignore = true)
    SystemUser toEntity(SystemUserCreateRequestDTO dtoRequest);

    default SystemUser toEntity(@NonNull SystemUserUpdateRequestDTO dtoRequest) {
        Set<SimpleGrantedAuthority> authorities = dtoRequest.getAuthorities().stream()
                .map(RoleAuthorities::toAuthority).collect(toSet());
        return new SystemUser(null, "", dtoRequest.getPassword(), authorities);
    }

    default Set<Role> map(@NonNull
                          // Was not possible resolve warning because of mapstruct
                          // therefore I suppress the warning
                          @SuppressWarnings("java:S4968")
                          Collection<? extends SimpleGrantedAuthority> value) {
        return value.stream().map(RoleAuthorities::toRole).collect(toSet());
    }

    /** Used by the generated toEntity methods to turn the requested roles into stored authorities. */
    default SimpleGrantedAuthority map(Role role) {
        return RoleAuthorities.toAuthority(role);
    }

    List<SystemUserResponseDTO> toDtoResponseList(List<SystemUser> all);
}
