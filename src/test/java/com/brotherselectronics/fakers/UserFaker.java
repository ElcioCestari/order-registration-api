package com.brotherselectronics.fakers;

import com.brotherselectronics.orderregistration.identity.domain.entities.SystemUser;

import static java.util.UUID.randomUUID;

public class UserFaker {

    private final String login = randomUUID().toString().substring(0, 10);
    private final String password = "$2a$10$CKtbFy2R0qxNLPF.d6Jaeuf1UQOmDxSQFh/1ToxNEaxgxgnIy6SUC"; //elcio123

    public SystemUser getEntity() {
        return SystemUser.Factory.buildAdmin(login, password);
    }
}
