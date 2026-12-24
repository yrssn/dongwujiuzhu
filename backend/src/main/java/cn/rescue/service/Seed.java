package cn.rescue.service;

import cn.rescue.dao.UserAccountMapper;
import cn.rescue.model.RescueOrder;
import cn.rescue.model.UserAccount;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class Seed implements CommandLineRunner {
  final UserAccountMapper users;
  final RescueService service;
  final BCryptPasswordEncoder encoder;

  @Value("${rescue.seed:false}")
  boolean enabled;

  public Seed(UserAccountMapper u, RescueService s, BCryptPasswordEncoder e) {
    users = u;
    service = s;
    encoder = e;
  }

  @org.springframework.transaction.annotation.Transactional
  public void run(String... args) {
    if (!enabled || users.selectCount(null) > 0) return;
    String[] roles = {"ADMIN", "CITIZEN", "VOLUNTEER"},
        names = {"救助调度员", "热心市民", "林晓 · 志愿者"},
        accounts = {"admin", "citizen", "volunteer"};
    List<UserAccount> list = new ArrayList<>();
    for (int i = 0; i < 3; i++) {
      UserAccount u = new UserAccount();
      u.username = accounts[i];
      u.name = names[i];
      u.passwordHash = encoder.encode("Rescue123!");
      u.role = roles[i];
      u.enabled = 1;
      u.available = 1;
      u.phone = "1380000000" + i;
      u.area = "滨江区";
      u.skills = "动物基础护理、现场救助";
      u.applicationStatus = i == 2 ? "APPROVED" : "NONE";
      users.insert(u);
      list.add(u);
    }
    String[] addresses = {
      "滨江公园东侧步道", "大学城南门绿化带", "望江路公交站旁", "社区服务中心后院", "河畔小区北门", "城市图书馆停车场", "江南大道天桥下", "市民广场东侧"
    };
    for (int i = 0; i < 8; i++) {
      RescueOrder o =
          service.report(
              list.get(1),
              new HashMap<>(
                  Map.of(
                      "animal",
                      i % 3 == 0 ? "狗" : "猫",
                      "quantity",
                      1,
                      "description",
                      "演示数据：发现一只流浪动物，需要现场确认身体情况并提供帮助。",
                      "address",
                      addresses[i],
                      "contact",
                      "13800000001",
                      "latitude",
                      30.20 + i * 0.003,
                      "longitude",
                      120.20 + i * 0.002)));
      if (i > 0)
        service.action(
            o.id,
            list.get(0),
            Map.of("action", "APPROVE", "priority", i % 2 == 0 ? "URGENT" : "NORMAL"));
      if (i > 2)
        service.action(
            o.id, list.get(0), Map.of("action", "ASSIGN", "volunteerId", list.get(2).id));
      if (i > 4) service.action(o.id, list.get(2), Map.of("action", "ACCEPT"));
      if (i > 5) service.action(o.id, list.get(2), Map.of("action", "START"));
      if (i > 6)
        service.action(
            o.id, list.get(2), Map.of("action", "COMPLETE", "note", "已送至合作救助点，完成基础检查与安置。"));
      o = service.orders().selectById(o.id);
      o.createdAt = LocalDateTime.now().minusDays(7 - i).toString();
      service.orders().updateById(o);
    }
  }
}
