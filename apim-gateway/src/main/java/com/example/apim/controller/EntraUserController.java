package com.example.apim.controller;

import com.example.apim.service.EntraUserService;
import com.example.apim.service.EntraUserService.AddRequest;
import com.example.apim.service.EntraUserService.RoleView;
import com.example.apim.service.EntraUserService.UserView;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

import java.util.List;

/** Admin endpoints (SCOPE_apim.admin) that manage API access in Microsoft Entra. */
@RestController
@RequestMapping("/admin")
public class EntraUserController {

    private final EntraUserService users;

    public EntraUserController(EntraUserService users) {
        this.users = users;
    }

    @GetMapping("/roles")
    public Mono<List<RoleView>> roles() {
        return users.roles();
    }

    @GetMapping("/users")
    public Mono<List<UserView>> list() {
        return users.list();
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<UserView> add(@RequestBody AddRequest request) {
        return users.add(request);
    }

    @DeleteMapping("/users/{assignmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> remove(@PathVariable("assignmentId") String assignmentId) {
        return users.remove(assignmentId);
    }
}
