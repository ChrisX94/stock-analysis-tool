package idv.xchris.twstock.user.controller;


import idv.xchris.twstock.user.dto.LoginRequestDto;
import idv.xchris.twstock.user.model.User;
import idv.xchris.twstock.user.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/user")
public class UserController {

    @Autowired
    private UserService userSer;

    @PostMapping("/findByUsername")
    public User findByUsername(@RequestBody LoginRequestDto userinfo ) {
        User user = userSer.findByUsername(userinfo.getUsername());
        if(user == null) {
            return null;
        }else if(user.getPasswordHash().equals(userinfo.getPassword())) {
            return user;
        }else{
            return null;
        }

    }

}
