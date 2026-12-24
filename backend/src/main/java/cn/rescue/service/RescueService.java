package cn.rescue.service;

import cn.rescue.dao.*;
import cn.rescue.model.*;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import java.time.LocalDateTime;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RescueService {
  final RescueOrderMapper orders;
  final UserAccountMapper users;
  final OrderEventMapper events;
  final NoticeMapper notices;
  final RescueGroupMemberMapper groups;

  public RescueService(
      RescueOrderMapper o,
      UserAccountMapper u,
      OrderEventMapper e,
      NoticeMapper n,
      RescueGroupMemberMapper g) {
    orders = o;
    users = u;
    events = e;
    notices = n;
    groups = g;
  }

  public RescueOrderMapper orders() {
    return orders;
  }

  public OrderEventMapper events() {
    return events;
  }

  public NoticeMapper notices() {
    return notices;
  }

  public static String now() {
    return LocalDateTime.now().toString();
  }

  public static void require(boolean ok, String message) {
    if (!ok) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
  }

  public static String text(Map<String, Object> b, String key, int max) {
    String s = Objects.toString(b.get(key), "").trim();
    require(s.length() <= max, key + "过长");
    return s;
  }

  public static String required(Map<String, Object> b, String key, int max) {
    String s = text(b, key, max);
    require(!s.isBlank(), "请填写" + key);
    return s;
  }

  public RescueOrder readable(Long id, UserAccount u) {
    RescueOrder o = orders.selectById(id);
    if (o == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "工单不存在");
    if (!u.role.equals("ADMIN") && !u.id.equals(o.reporterId) && !u.id.equals(o.volunteerId))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "无权查看该工单");
    return enrich(List.of(o)).get(0);
  }

  public List<RescueOrder> enrich(List<RescueOrder> list) {
    if (list.isEmpty()) return list;
    Map<Long, RescueGroupMember> index = new HashMap<>();
    for (RescueGroupMember g : groups.selectBatchIds(list.stream().map(o -> o.id).toList()))
      index.put(g.orderId, g);
    for (RescueOrder o : list) {
      RescueGroupMember g = index.get(o.id);
      if (g != null) {
        o.groupId = g.groupId;
        o.groupSize = g.groupSize;
      }
    }
    return list;
  }

  @Transactional
  public List<RescueOrder> reportGroup(UserAccount u, Map<String, Object> b) {
    require(b.get("animals") instanceof List<?>, "请填写动物明细");
    List<?> rows = (List<?>) b.get("animals");
    require(!rows.isEmpty() && rows.size() <= 20, "动物明细应为1至20项");
    String groupId = UUID.randomUUID().toString();
    List<RescueOrder> result = new ArrayList<>();
    for (Object row : rows) {
      require(row instanceof Map<?, ?>, "动物明细格式不正确");
      Map<?, ?> item = (Map<?, ?>) row;
      Map<String, Object> body = new HashMap<>(b);
      body.put("animal", item.get("animal"));
      body.put("quantity", item.get("quantity"));
      require(item.get("quantity") != null, "请填写每项动物的数量");
      RescueOrder o = report(u, body);
      RescueGroupMember g = new RescueGroupMember();
      g.orderId = o.id;
      g.groupId = groupId;
      g.groupSize = rows.size();
      groups.insert(g);
      o.groupId = groupId;
      o.groupSize = rows.size();
      result.add(o);
    }
    return result;
  }

  void volunteer(UserAccount u) {
    if (!"VOLUNTEER".equals(u.role))
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅志愿者可进入任务大厅");
    require(u.enabled == 1, "账号已停用");
  }

  public List<Map<String, Object>> hall(UserAccount u) {
    volunteer(u);
    List<RescueOrder> list =
        enrich(
            orders.selectList(
                new QueryWrapper<RescueOrder>()
                    .eq("status", "WAITING")
                    .isNull("volunteer_id")
                    .orderByDesc("id")
                    .last("LIMIT 500")));
    return list.stream()
        .map(
            o -> {
              Map<String, Object> item = new LinkedHashMap<>();
              item.put("id", o.id);
              item.put("animal", o.animal);
              item.put("quantity", o.quantity);
              item.put("address", o.address);
              item.put("description", o.description);
              item.put("priority", o.priority);
              item.put("status", o.status);
              item.put("createdAt", o.createdAt);
              item.put("groupId", o.groupId);
              item.put("groupSize", o.groupSize);
              return item;
            })
        .toList();
  }

  @Transactional
  public List<RescueOrder> claim(UserAccount u, Map<String, Object> b) {
    volunteer(u);
    require(u.available == 1, "请先在个人中心开启可接单状态");
    require(b.get("ids") instanceof List<?>, "请选择工单");
    List<?> raw = (List<?>) b.get("ids");
    require(!raw.isEmpty() && raw.size() <= 20, "每次可选择1至20单");
    SortedSet<Long> ids = new TreeSet<>();
    for (Object value : raw) ids.add(Long.valueOf(Objects.toString(value, "0")));
    require(ids.size() == raw.size() && ids.first() > 0, "工单编号不正确或重复");
    List<RescueOrder> claimed = new ArrayList<>();
    for (Long id : ids) {
      RescueOrder o = orders.selectById(id);
      if (o == null || !"WAITING".equals(o.status) || o.volunteerId != null)
        throw new ResponseStatusException(HttpStatus.CONFLICT, "所选工单已变化，本次均未接单，请刷新后重新选择");
      int updated =
          orders.update(
              null,
              new UpdateWrapper<RescueOrder>()
                  .eq("id", id)
                  .eq("status", "WAITING")
                  .isNull("volunteer_id")
                  .eq("version", o.version)
                  .set("status", "ACCEPTED")
                  .set("volunteer_id", u.id)
                  .set("version", o.version + 1)
                  .set("updated_at", now()));
      if (updated != 1)
        throw new ResponseStatusException(HttpStatus.CONFLICT, "所选工单已被领取，本次均未接单，请刷新后重新选择");
      o.status = "ACCEPTED";
      o.volunteerId = u.id;
      event(o, u, "CLAIM", "志愿者从任务大厅自主接单");
      Set<Long> recipients = new HashSet<>(List.of(u.id, o.reporterId));
      for (UserAccount a :
          users.selectList(new QueryWrapper<UserAccount>().eq("role", "ADMIN").eq("enabled", 1)))
        recipients.add(a.id);
      for (Long uid : recipients)
        notice(uid, id, "工单 #" + id + " 已接单", u.name + "已领取" + o.animal + "救助任务");
      claimed.add(orders.selectById(id));
    }
    return enrich(claimed);
  }

  public void notice(Long uid, Long oid, String title, String content) {
    if (uid == null) return;
    Notice n = new Notice();
    n.userId = uid;
    n.orderId = oid;
    n.title = title;
    n.content = content;
    n.isRead = 0;
    n.createdAt = now();
    notices.insert(n);
  }

  void event(RescueOrder o, UserAccount u, String action, String note) {
    OrderEvent e = new OrderEvent();
    e.orderId = o.id;
    e.actorId = u.id;
    e.action = action;
    e.note = note;
    e.createdAt = now();
    events.insert(e);
  }

  @Transactional
  public RescueOrder report(UserAccount u, Map<String, Object> b) {
    RescueOrder o = new RescueOrder();
    o.reporterId = u.id;
    o.animal = required(b, "animal", 30);
    o.quantity = Integer.valueOf(Objects.toString(b.get("quantity"), "1"));
    require(o.quantity > 0 && o.quantity <= 100, "数量应为1至100");
    o.description = required(b, "description", 1500);
    o.address = required(b, "address", 300);
    o.contact = required(b, "contact", 60);
    o.photos = text(b, "photos", 3000);
    o.latitude = b.get("latitude") == null ? null : Double.valueOf(b.get("latitude").toString());
    o.longitude = b.get("longitude") == null ? null : Double.valueOf(b.get("longitude").toString());
    require((o.latitude == null) == (o.longitude == null), "经纬度需同时填写");
    if (o.latitude != null)
      require(
          Double.isFinite(o.latitude)
              && Double.isFinite(o.longitude)
              && Math.abs(o.latitude) <= 90
              && Math.abs(o.longitude) <= 180,
          "坐标不正确");
    o.priority = "NORMAL";
    o.status = "PENDING";
    o.version = 0;
    o.createdAt = now();
    o.updatedAt = o.createdAt;
    orders.insert(o);
    event(o, u, "REPORT", "提交救助线索");
    for (UserAccount a :
        users.selectList(new QueryWrapper<UserAccount>().eq("role", "ADMIN").eq("enabled", 1)))
      notice(a.id, o.id, "新线索待审核", o.address);
    return o;
  }

  @Transactional
  public void deleteOrder(Long id, UserAccount u) {
    if (!"ADMIN".equals(u.role)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅管理员可删除工单");
    RescueOrder o = readable(id, u);
    require(Set.of("COMPLETED", "REJECTED", "CANCELLED").contains(o.status), "请先取消未结束的工单，再删除");
    int deleted = orders.delete(new QueryWrapper<RescueOrder>().eq("id", id).eq("version", o.version).eq("status", o.status));
    if (deleted != 1) throw new ResponseStatusException(HttpStatus.CONFLICT, "工单已变化，请刷新");
    events.delete(new QueryWrapper<OrderEvent>().eq("order_id", id));
    notices.delete(new QueryWrapper<Notice>().eq("order_id", id));
    groups.deleteById(id);
    if (o.groupId != null) groups.update(null, new UpdateWrapper<RescueGroupMember>().eq("group_id", o.groupId).setSql("group_size = group_size - 1"));
    // Uploaded photos may be shared by sibling orders, so retain the files.
  }

  @Transactional
  public RescueOrder action(Long id, UserAccount u, Map<String, Object> b) {
    RescueOrder o = readable(id, u);
    String a = required(b, "action", 30), note = text(b, "note", 1500);
    String old = o.status;
    Long previous = o.volunteerId;
    boolean admin = u.role.equals("ADMIN"), owner = u.id.equals(o.volunteerId);
    String next = null;
    switch (a) {
      case "APPROVE":
        require(admin && old.equals("PENDING"), "只能审核待审核工单");
        next = "WAITING";
        String p = text(b, "priority", 20);
        o.priority = Set.of("NORMAL", "URGENT", "CRITICAL").contains(p) ? p : "NORMAL";
        break;
      case "REJECT":
        require(admin && old.equals("PENDING"), "当前不能驳回");
        require(!note.isBlank(), "请填写驳回原因");
        next = "REJECTED";
        break;
      case "ASSIGN":
        require(admin && old.equals("WAITING"), "只有待派单工单可以派单");
        Long vid = Long.valueOf(Objects.toString(b.get("volunteerId"), "0"));
        UserAccount v = users.selectById(vid);
        require(
            v != null && v.enabled == 1 && v.role.equals("VOLUNTEER") && v.available == 1,
            "志愿者不可接单");
        o.volunteerId = vid;
        next = "ASSIGNED";
        break;
      case "ACCEPT":
        require(owner && u.role.equals("VOLUNTEER") && old.equals("ASSIGNED"), "当前不能接单");
        next = "ACCEPTED";
        break;
      case "DECLINE":
        require(owner && old.equals("ASSIGNED"), "当前不能拒单");
        require(!note.isBlank(), "请填写拒单原因");
        o.volunteerId = null;
        next = "WAITING";
        break;
      case "UNASSIGN":
        require(admin && Set.of("ASSIGNED", "ACCEPTED").contains(old), "当前不能撤回派单");
        require(!note.isBlank(), "请填写撤回原因");
        o.volunteerId = null;
        next = "WAITING";
        break;
      case "START":
        require(owner && old.equals("ACCEPTED"), "请先接单");
        next = "RESCUING";
        break;
      case "COMPLETE":
        require(owner && old.equals("RESCUING"), "只有救助中任务可以完成");
        require(!note.isBlank(), "请填写救助结果");
        o.result = note;
        o.resultPhotos = text(b, "photos", 3000);
        next = "COMPLETED";
        break;
      case "CANCEL":
        require(
            (admin && !Set.of("COMPLETED", "CANCELLED", "REJECTED").contains(old))
                || (u.id.equals(o.reporterId) && old.equals("PENDING")),
            "当前不能取消");
        require(!note.isBlank(), "请填写取消原因");
        next = "CANCELLED";
        break;
      case "PROGRESS":
        require(owner && old.equals("RESCUING"), "只有救助中任务可记录进展");
        require(!note.isBlank(), "请填写处理进展或异常情况");
        next = old;
        break;
      default:
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不支持的操作");
    }
    UpdateWrapper<RescueOrder> w =
        new UpdateWrapper<RescueOrder>()
            .eq("id", id)
            .eq("version", o.version)
            .eq("status", old)
            .set("status", next)
            .set("volunteer_id", o.volunteerId)
            .set("priority", o.priority)
            .set("result", o.result)
            .set("result_photos", o.resultPhotos)
            .set("updated_at", now())
            .set("version", o.version + 1);
    if (orders.update(null, w) != 1)
      throw new ResponseStatusException(HttpStatus.CONFLICT, "工单已变化，请刷新重试");
    o.status = next;
    event(o, u, a, note);
    Set<Long> recipients = new HashSet<>();
    recipients.add(o.reporterId);
    if (o.volunteerId != null) recipients.add(o.volunteerId);
    if (previous != null) recipients.add(previous);
    for (UserAccount x :
        users.selectList(new QueryWrapper<UserAccount>().eq("role", "ADMIN").eq("enabled", 1)))
      recipients.add(x.id);
    String actionLabel =
        switch (a) {
          case "APPROVE" -> "审核通过";
          case "REJECT" -> "审核驳回";
          case "ASSIGN" -> "已指派志愿者";
          case "ACCEPT" -> "志愿者已接单";
          case "DECLINE" -> "志愿者拒单，等待重新调度";
          case "UNASSIGN" -> "已撤回派单";
          case "START" -> "已开始救助";
          case "COMPLETE" -> "救助已完成";
          case "CANCEL" -> "工单已取消";
          default -> "救助进展更新";
        };
    for (Long uid : recipients)
      notice(uid, id, "工单 #" + id + " 状态更新", actionLabel + (note.isBlank() ? "" : "：" + note));
    return orders.selectById(id);
  }
}
