package mayday.controllers;

import mayday.security.AccountDetails;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/auth")
@ResponseBody
public class TestAuthController {

    @GetMapping
    public List<String> test(Authentication authentication) {
        var authorities = authentication.getAuthorities();
        return authorities.stream().map(GrantedAuthority::getAuthority).toList();
    }

}
