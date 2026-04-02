package idv.xchris.twstock.user.service;

import idv.xchris.twstock.user.model.User;

import java.util.List;

public interface UserService {
    User findByUsername(String username);
    List<User> findAll();
    List<String> getTelegramIdList();
}
