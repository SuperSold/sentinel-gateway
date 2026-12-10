package com.mubashir.springbootlearning.controller;

import com.mubashir.springbootlearning.dto.HelloResponse;
import com.mubashir.springbootlearning.service.HelloService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@Tag(name = "Example Resource")
@SecurityRequirement(name = "bearerAuth")
public class HelloController {

    private final HelloService helloService;

    public HelloController(HelloService helloService) {
        this.helloService = helloService;
    }

    @GetMapping("/api/hello")
    public HelloResponse sayHello() {
        return helloService.getMessage();
    }

}
