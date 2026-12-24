package cn.rescue.controller;

import static cn.rescue.service.RescueService.*;

import cn.rescue.config.SecurityConfig;
import cn.rescue.dao.*;
import cn.rescue.model.*;
import cn.rescue.service.RescueService;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class Api {
  final UserAccountMapper users;
  final AuthSessionMapper sessions;
  final RescueService service;
  final BCryptPasswordEncoder encoder;

  public Api(UserAccountMapper u, AuthSessionMapper s, RescueService r, BCryptPasswordEncoder e) {
    users = u;
    sessions = s;
    service = r;
    encoder = e;
  }

  UserAccount me(Authentication a) {
    return users.selectById((Long) a.getPrincipal());
  }

  @GetMapping("/health")
  Object health() {
    return Map.of("status", "UP");
  }

  @PostMapping("/auth/register")
  Object register(@RequestBody Map<String, Object> b) {
    UserAccount u = new UserAccount();
    u.username = required(b, "username", 40);
    require(u.username.matches("[a-zA-Z0-9_]{3,40}"), "账号为3至40位字母、数字、下划线");
    String p = required(b, "password", 72);
    require(p.length() >= 8, "密码至少8位");
    u.passwordHash = encoder.encode(p);
    u.name = required(b, "name", 40);
    u.phone = text(b, "phone", 30);
    u.role = "CITIZEN";
    u.enabled = 1;
    u.available = 1;
    u.applicationStatus = "NONE";
    users.insert(u);
    return u;
  }

  @PostMapping("/auth/login")
  Object login(@RequestBody Map<String, Object> b) {
    UserAccount u =
        users.selectOne(new QueryWrapper<UserAccount>().eq("username", text(b, "username", 40)));
    if (u == null || u.enabled != 1 || !encoder.matches(text(b, "password", 72), u.passwordHash))
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "账号或密码不正确，或账号已停用");
    String token = UUID.randomUUID().toString() + UUID.randomUUID();
    AuthSession s = new AuthSession();
    s.userId = u.id;
    s.tokenHash = SecurityConfig.hash(token);
    s.expiresAt = LocalDateTime.now().plusHours(12).toString();
    sessions.insert(s);
    return Map.of("token", token, "user", u);
  }

  @PostMapping("/auth/logout")
  Object logout(@RequestHeader("Authorization") String h) {
    sessions.delete(
        new QueryWrapper<AuthSession>().eq("token_hash", SecurityConfig.hash(h.substring(7))));
    return Map.of("ok", true);
  }

  @GetMapping("/me")
  Object profile(Authentication a) {
    return me(a);
  }

  @PutMapping("/me")
  Object profile(Authentication a, @RequestBody Map<String, Object> b) {
    UserAccount u = me(a);
    u.name = required(b, "name", 40);
    u.phone = text(b, "phone", 30);
    u.area = text(b, "area", 100);
    u.skills = text(b, "skills", 300);
    u.available =
        Boolean.FALSE.equals(b.get("available")) || "0".equals(Objects.toString(b.get("available")))
            ? 0
            : 1;
    users.updateById(u);
    return u;
  }

  @PostMapping("/me/apply")
  @Transactional
  Object apply(Authentication a, @RequestBody Map<String, Object> b) {
    UserAccount u = me(a);
    require(u.role.equals("CITIZEN") && !"PENDING".equals(u.applicationStatus), "已经是志愿者或申请正在审核");
    u.area = required(b, "area", 100);
    u.skills = required(b, "skills", 300);
    u.phone = required(b, "phone", 30);
    u.applicationStatus = "PENDING";
    u.applicationNote = "";
    users.updateById(u);
    for (UserAccount admin : users.selectList(new QueryWrapper<UserAccount>().eq("role", "ADMIN")))
      service.notice(admin.id, null, "志愿者申请待审核", u.name + "申请成为志愿者");
    return u;
  }

  @GetMapping("/orders")
  Object orders(
      Authentication a,
      @RequestParam(defaultValue = "") String status,
      @RequestParam(defaultValue = "") String keyword,
      @RequestParam(defaultValue = "mine") String scope) {
    UserAccount u = me(a);
    QueryWrapper<RescueOrder> q = new QueryWrapper<>();
    if (!u.role.equals("ADMIN")) {
      if (scope.equals("tasks") && u.role.equals("VOLUNTEER")) q.eq("volunteer_id", u.id);
      else q.eq("reporter_id", u.id);
    }
    if (!status.isBlank()) q.eq("status", status);
    if (!keyword.isBlank())
      q.and(
          w ->
              w.like("address", keyword)
                  .or()
                  .like("animal", keyword)
                  .or()
                  .like("description", keyword));
    q.orderByDesc("id").last("LIMIT 500");
    return service.enrich(service.orders().selectList(q));
  }

  @PostMapping("/reports")
  Object reportGroup(Authentication a, @RequestBody Map<String, Object> b) {
    return Map.of("orders", service.reportGroup(me(a), b));
  }

  @GetMapping("/hall")
  Object hall(Authentication a) {
    return service.hall(me(a));
  }

  @PostMapping("/hall/claim")
  Object claim(Authentication a, @RequestBody Map<String, Object> b) {
    return Map.of("orders", service.claim(me(a), b));
  }

  @PostMapping("/orders")
  Object report(Authentication a, @RequestBody Map<String, Object> b) {
    return service.report(me(a), b);
  }

  @GetMapping("/orders/{id}")
  Object order(Authentication a, @PathVariable Long id) {
    RescueOrder o = service.readable(id, me(a));
    return Map.of(
        "order",
        o,
        "events",
        service
            .events()
            .selectList(new QueryWrapper<OrderEvent>().eq("order_id", id).orderByAsc("id")));
  }

  @PostMapping("/orders/{id}/actions")
  Object action(Authentication a, @PathVariable Long id, @RequestBody Map<String, Object> b) {
    return service.action(id, me(a), b);
  }

  @DeleteMapping("/admin/orders/{id}")
  Object deleteOrder(Authentication a, @PathVariable Long id) {
    service.deleteOrder(id, me(a));
    return Map.of("ok", true);
  }

  @GetMapping("/messages")
  Object messages(Authentication a) {
    return service
        .notices()
        .selectList(
            new QueryWrapper<Notice>().eq("user_id", me(a).id).orderByDesc("id").last("LIMIT 200"));
  }

  @PostMapping("/messages/{id}/read")
  Object read(Authentication a, @PathVariable Long id) {
    service
        .notices()
        .update(
            null,
            new UpdateWrapper<Notice>().eq("id", id).eq("user_id", me(a).id).set("is_read", 1));
    return Map.of("ok", true);
  }

  @GetMapping("/admin/users")
  Object users() {
    return users.selectList(new QueryWrapper<UserAccount>().orderByDesc("id"));
  }

  @PostMapping("/admin/users/{id}")
  @Transactional
  Object userUpdate(Authentication a, @PathVariable Long id, @RequestBody Map<String, Object> b) {
    UserAccount u = users.selectById(id);
    require(u != null, "用户不存在");
    require(!u.role.equals("ADMIN"), "此入口不能更改管理员");
    String action = required(b, "action", 20);
    if (action.equals("APPROVE")) {
      require("PENDING".equals(u.applicationStatus), "没有待审核申请");
      u.applicationStatus = "APPROVED";
      u.role = "VOLUNTEER";
      u.applicationNote = "申请已通过";
    } else if (action.equals("REJECT")) {
      require("PENDING".equals(u.applicationStatus), "没有待审核申请");
      u.applicationStatus = "REJECTED";
      u.applicationNote = required(b, "note", 300);
    } else if (action.equals("TOGGLE")) {
      if (u.enabled == 1)
        require(
            service
                    .orders()
                    .selectCount(
                        new QueryWrapper<RescueOrder>()
                            .eq("volunteer_id", id)
                            .in("status", List.of("ASSIGNED", "ACCEPTED", "RESCUING")))
                == 0,
            "请先处理该志愿者的未完成任务");
      u.enabled = u.enabled == 1 ? 0 : 1;
    } else require(false, "不支持的操作");
    users.updateById(u);
    service.notice(
        u.id, null, "账号或志愿者申请更新", u.applicationNote == null ? "账号状态已更新" : u.applicationNote);
    return u;
  }

  @GetMapping("/admin/stats")
  Object stats() {
    List<RescueOrder> all = service.orders().selectList(null);
    Map<String, Long> status =
        all.stream()
            .collect(Collectors.groupingBy(o -> o.status, TreeMap::new, Collectors.counting()));
    Map<String, Long> animal =
        all.stream()
            .collect(Collectors.groupingBy(o -> o.animal, TreeMap::new, Collectors.counting()));
    Map<String, Long> trend =
        all.stream()
            .collect(
                Collectors.groupingBy(
                    o -> o.createdAt.substring(0, 10), TreeMap::new, Collectors.counting()));
    long valid =
        all.stream().filter(o -> !Set.of("REJECTED", "CANCELLED").contains(o.status)).count();
    long done = status.getOrDefault("COMPLETED", 0L);
    return Map.of(
        "total",
        all.size(),
        "completed",
        done,
        "pending",
        status.getOrDefault("PENDING", 0L),
        "active",
        all.stream()
            .filter(o -> Set.of("ASSIGNED", "ACCEPTED", "RESCUING").contains(o.status))
            .count(),
        "completionRate",
        valid == 0 ? 0 : Math.round(1000.0 * done / valid) / 10.0,
        "status",
        status,
        "animal",
        animal,
        "trend",
        trend);
  }

  @PostMapping("/uploads")
  Object upload(@RequestParam("file") MultipartFile file) throws IOException {
    require(!file.isEmpty() && file.getSize() <= 5 * 1024 * 1024, "请选择5MB以内的图片");
    byte[] bytes = file.getBytes();
    String ext = null;
    if (bytes.length > 8
        && bytes[0] == (byte) 0x89
        && bytes[1] == 0x50
        && bytes[2] == 0x4e
        && bytes[3] == 0x47) ext = "png";
    if (bytes.length > 3
        && bytes[0] == (byte) 0xff
        && bytes[1] == (byte) 0xd8
        && bytes[2] == (byte) 0xff) ext = "jpg";
    require(ext != null, "仅支持PNG或JPEG图片");
    try (var in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
      var readers = ImageIO.getImageReaders(in);
      require(readers.hasNext(), "图片无效");
      var r = readers.next();
      try {
        r.setInput(in);
        require((long) r.getWidth(0) * r.getHeight(0) <= 25000000, "图片尺寸过大");
      } finally {
        r.dispose();
      }
    }
    String name = UUID.randomUUID() + "." + ext;
    Path dir = Path.of("uploads");
    Files.createDirectories(dir);
    Files.write(dir.resolve(name), bytes);
    return Map.of("url", "/api/uploads/" + name);
  }

  @GetMapping("/uploads/{name}")
  Object image(@PathVariable String name) throws IOException {
    require(name.matches("[a-f0-9-]{36}\\.(jpg|png)"), "文件名无效");
    Path p = Path.of("uploads", name);
    if (!Files.exists(p)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "图片不存在");
    return ResponseEntity.ok()
        .contentType(name.endsWith("png") ? MediaType.IMAGE_PNG : MediaType.IMAGE_JPEG)
        .body(new FileSystemResource(p));
  }
}
