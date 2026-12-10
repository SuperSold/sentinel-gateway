package com.mubashir.springbootlearning.controller;

import com.mubashir.springbootlearning.dto.HelloResponse;
import com.mubashir.springbootlearning.service.HelloService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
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