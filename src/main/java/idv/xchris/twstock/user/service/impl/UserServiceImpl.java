package idv.xchris.twstock.user.service.impl;

import idv.xchris.twstock.user.model.User;
import idv.xchris.twstock.user.repository.UserRepository;
import idv.xchris.twstock.user.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class UserServiceImpl implements UserService {

    @Autowired
    private UserRepository userRepo;

    @Override
    public User findByUsername(String username) {
        User user = userRepo.findByUsername(username).orElse(null);
        return user;
    }
    @Override
    public List<User> findAll() {
        return userRepo.findAll();
    }
    @Override
    public List<String> getTelegramIdList() {
        return userRepo.getTelegramIdList();
    }
}
