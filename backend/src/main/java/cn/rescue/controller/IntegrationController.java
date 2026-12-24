package cn.rescue.controller;

import cn.rescue.service.IntegrationService;
import cn.rescue.service.RescueService;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class IntegrationController {
  private final IntegrationService integrations;

  public IntegrationController(IntegrationService service) {
    integrations = service;
  }

  @GetMapping("/admin/settings")
  Object settings() {
    return integrations.adminView();
  }

  @PutMapping("/admin/settings")
  Object save(@RequestBody Map<String, Object> b, Authentication a) {
    return integrations.save(b, (Long) a.getPrincipal());
  }

  @GetMapping("/config/client")
  Object client() {
    return integrations.publicView();
  }

  @PostMapping("/admin/settings/test-ai")
  Object test(@RequestBody Map<String, Object> b) throws Exception {
    return integrations.recognize(RescueService.required(b, "url", 200));
  }

  @PostMapping("/recognize")
  Object recognize(@RequestBody Map<String, Object> b) throws Exception {
    return integrations.recognize(RescueService.required(b, "url", 200));
  }
}
