package dev.linktracker.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PageController {
  @GetMapping("/")
  String root() {
    return "redirect:/app";
  }

  @GetMapping("/login")
  String login() {
    return "login";
  }

  @GetMapping("/app")
  String app() {
    return "app";
  }
}
