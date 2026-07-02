package org.example.service;

import org.example.model.User;
import org.example.util.QueryHelper;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class UserService {
    private final AccountService accountService;
    private final QueryHelper queryHelper;

    public UserService(AccountService accountService, QueryHelper queryHelper) {
        this.accountService = accountService;
        this.queryHelper = queryHelper;
    }

    public User createUser(String login) {
        User userForReturn = queryHelper.executeInTransaction(session -> {
            User user = new User(login);
            try {
                session.persist(user);
            } catch (ConstraintViolationException e) {
                throw new IllegalArgumentException("Пользователь с таким логином уже существует.");
            }
            return user;
        });
        accountService.createAccount(userForReturn.getId());

        // Для вывода с accountList
        return queryHelper.execute(session -> session.get(User.class, userForReturn.getId()));
    }

    public List<User> getAllUsers() {
        return queryHelper.execute(session ->
                session.createQuery("select u from User u join fetch u.accountList", User.class).list());
    }
}
