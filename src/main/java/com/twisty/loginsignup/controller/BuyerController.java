package com.twisty.loginsignup.controller;


import org.springframework.web.bind.annotation.*;



@RestController
@RequestMapping("/buyer")
class BuyerController {

    @GetMapping("/hello")
    public String helloBuyer() {
        return "Hello, BUYER!";
    }
}
