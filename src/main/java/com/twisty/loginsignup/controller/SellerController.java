package com.twisty.loginsignup.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/seller")
class SellerController {

    @GetMapping("/hello")
    public String helloSeller() {
        return "Hello, SELLER!";
    }
}
