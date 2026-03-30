package idv.xchris.twstock.user.service;

import idv.xchris.twstock.user.model.User;

public interface UserService {
    User findByUsername(String username);
}
