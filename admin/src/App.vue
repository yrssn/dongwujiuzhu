<template>
  <div v-if="!user" class="login">
    <div class="login-story">
      <div class="brand">◈ 守护 PAW RESCUE</div>
      <h1>让每一条求助，<br />都有温暖的回应。</h1>
      <p>流浪动物救助上报与志愿者调度系统</p>
      <div class="orbit">♡<span>线索连接行动 · 善意抵达现场</span></div>
    </div>
    <el-card class="login-card"
      ><small>RESCUE OPERATIONS</small>
      <h2>欢迎回到调度台</h2>
      <p>使用管理员账号登录</p>
      <el-form @submit.native.prevent="login"
        ><el-form-item
          ><el-input v-model="auth.username" placeholder="账号" /></el-form-item
        ><el-form-item
          ><el-input
            v-model="auth.password"
            show-password
            placeholder="密码" /></el-form-item
        ><el-button type="primary" native-type="submit" :loading="busy"
          >登录工作台</el-button
        ></el-form
      >
      <p class="muted">本地演示：admin / Rescue123!</p></el-card
    >
  </div>
  <div v-else class="layout">
    <aside>
      <div class="brand">◈ 守护<span>动物救助调度中心</span></div>
      <div class="menu-label">工作空间</div>
      <button
        v-for="m in menus"
        :key="m.id"
        :class="{ selected: tab === m.id }"
        @click="switchTab(m.id)"
      >
        <i :class="m.icon" />{{ m.name
        }}<b v-if="m.id === 'messages' && unread">{{ unread }}</b>
      </button>
      <div class="side-note">
        每一次及时响应<br />都让生命多一份希望。<span>PAW RESCUE · 01</span>
      </div>
    </aside>
    <main>
      <header>
        <div>
          <span class="muted">救助协作平台 / {{ currentTitle }}</span>
          <h2>{{ currentTitle }}</h2>
        </div>
        <div>
          <el-tag type="success" effect="plain">管理端</el-tag
          ><span class="username">{{ user.name }}</span
          ><el-button size="small" @click="logout">退出</el-button>
        </div>
      </header>
      <Settings v-if="tab === 'settings'" />
      <template v-if="tab === 'dashboard'"
        ><section class="welcome">
          <div>
            <small>TOGETHER, WE MAKE A DIFFERENCE</small>
            <h1>让救助有序，让善意发生。</h1>
            <p>从一条线索到一次救助，在这里连接每一个行动。</p>
            <el-button @click="switchTab('orders')"
              >查看救助工单 <i class="el-icon-right"
            /></el-button>
          </div>
          <div class="welcome-art">♡<span>CARE / CONNECT / RESCUE</span></div>
        </section>
        <div class="metrics">
          <div v-for="m in metrics" :key="m.label">
            <span>{{ m.label }}</span
            ><strong>{{ m.value }}</strong
            ><small>{{ m.hint }}</small>
          </div>
        </div>
        <div class="charts">
          <el-card
            ><div slot="header">救助线索趋势 <small>按上报日期统计</small></div>
            <div ref="trend" class="chart" /></el-card
          ><el-card
            ><div slot="header">动物种类分布</div>
            <div ref="animal" class="chart"
          /></el-card>
        </div>
        <el-card
          ><div slot="header">
            工单状态分布
            <small
              >完成率 {{ stats.completionRate || 0 }}%（排除取消、驳回）</small
            >
          </div>
          <div ref="statusChart" class="chart short" /></el-card
      ></template>
      <template v-if="tab === 'orders'"
        ><div class="section-heading">
          <div>
            <h3>救助工单</h3>
            <p>跟进每一条线索的处理进度</p>
          </div>
          <el-button icon="el-icon-refresh" @click="loadOrders">刷新</el-button>
        </div>
        <el-card
          ><div class="filters">
            <el-input
              v-model="keyword"
              placeholder="搜索地址、动物或描述"
              clearable
              @keyup.enter.native="loadOrders"
            /><el-select
              v-model="status"
              placeholder="全部状态"
              clearable
              @change="loadOrders"
              ><el-option
                v-for="(v, k) in states"
                :key="k"
                :label="v"
                :value="k" /></el-select
            ><el-button type="primary" @click="loadOrders">查询</el-button>
          </div>
          <el-table :data="orders" v-loading="loading"
            ><el-table-column label="工单编号" width="100"
              ><template slot-scope="s"
                >#{{ String(s.row.id).padStart(4, "0") }}</template
              ></el-table-column
            ><el-table-column
              prop="animal"
              label="动物"
              width="85"
            /><el-table-column
              prop="quantity"
              label="数量"
              width="65"
            /><el-table-column label="同现场" width="145"
              ><template slot-scope="s"
                ><span v-if="s.row.groupId"
                  >{{ s.row.groupId.slice(0, 8) }} ·
                  {{ s.row.groupSize }}单</span
                ><span v-else>—</span></template
              ></el-table-column
            ><el-table-column
              prop="address"
              label="发现地点"
              min-width="180"
            /><el-table-column label="紧急程度" width="100"
              ><template slot-scope="s"
                ><el-tag
                  :type="s.row.priority === 'NORMAL' ? 'info' : 'danger'"
                  size="small"
                  >{{ priorities[s.row.priority] }}</el-tag
                ></template
              ></el-table-column
            ><el-table-column label="状态" width="120"
              ><template slot-scope="s"
                ><el-tag :type="color(s.row.status)" size="small">{{
                  states[s.row.status]
                }}</el-tag></template
              ></el-table-column
            ><el-table-column label="上报时间" width="160"
              ><template slot-scope="s">{{
                date(s.row.createdAt)
              }}</template></el-table-column
            ><el-table-column label="操作" width="100"
              ><template slot-scope="s"
                ><el-button type="text" @click="openOrder(s.row.id)"
                  >查看处理</el-button
                ><el-button type="text" style="color:#d9534f" :disabled="busy" @click="deleteOrder(s.row)">删除</el-button></template
              ></el-table-column
            ></el-table
          ><el-empty
            v-if="!orders.length"
            description="暂无符合条件的工单" /></el-card
      ></template>
      <template v-if="tab === 'users'"
        ><div class="section-heading">
          <div>
            <h3>用户与志愿者</h3>
            <p>审核志愿者资质，协调服务区域与任务</p>
          </div>
          <el-button @click="loadUsers">刷新</el-button>
        </div>
        <el-card
          ><el-table :data="users"
            ><el-table-column prop="name" label="姓名" /><el-table-column
              prop="username"
              label="账号"
            /><el-table-column label="角色"
              ><template slot-scope="s">{{
                roles[s.row.role]
              }}</template></el-table-column
            ><el-table-column prop="area" label="服务区域" /><el-table-column
              prop="skills"
              label="技能"
            /><el-table-column label="申请状态"
              ><template slot-scope="s">{{
                applications[s.row.applicationStatus]
              }}</template></el-table-column
            ><el-table-column label="操作" width="230"
              ><template slot-scope="s"
                ><template v-if="s.row.applicationStatus === 'PENDING'"
                  ><el-button type="text" @click="userAction(s.row, 'APPROVE')"
                    >通过申请</el-button
                  ><el-button type="text" @click="userAction(s.row, 'REJECT')"
                    >驳回</el-button
                  ></template
                ><el-button
                  v-if="s.row.role !== 'ADMIN'"
                  type="text"
                  @click="userAction(s.row, 'TOGGLE')"
                  >{{ s.row.enabled ? "停用" : "启用" }}</el-button
                ></template
              ></el-table-column
            ></el-table
          ></el-card
        ></template
      >
      <template v-if="tab === 'messages'"
        ><div class="section-heading">
          <div>
            <h3>消息中心</h3>
            <p>业务动态与待办提醒，每 10 秒自动刷新</p>
          </div>
        </div>
        <el-card
          ><div
            v-for="n in messages"
            :key="n.id"
            class="message"
            @click="readMessage(n)"
          >
            <span class="dot" :class="{ read: n.isRead }" />
            <div>
              <strong>{{ n.title }}</strong>
              <p>{{ n.content }}</p>
            </div>
            <time>{{ date(n.createdAt) }}</time>
          </div>
          <el-empty v-if="!messages.length" description="暂无消息" /></el-card
      ></template>
      <footer>守护 · 流浪动物救助上报与志愿者调度系统</footer>
    </main>
    <el-drawer title="工单详情与处理" :visible.sync="drawer" size="620px"
      ><div v-if="detail.order" class="detail">
        <div class="detail-heading">
          <h2>#{{ detail.order.id }} {{ detail.order.animal }}的救助线索</h2>
          <p v-if="detail.order.groupId">
            同现场 {{ detail.order.groupId.slice(0, 8) }} · 共
            {{ detail.order.groupSize }} 单，各单独立审核与处理。
          </p>
          <el-tag>{{ states[detail.order.status] }}</el-tag>
        </div>
        <el-descriptions :column="1" border
          ><el-descriptions-item label="现场描述">{{
            detail.order.description
          }}</el-descriptions-item
          ><el-descriptions-item label="地点">{{
            detail.order.address
          }}</el-descriptions-item
          ><el-descriptions-item label="坐标"
            >{{ detail.order.latitude }},
            {{ detail.order.longitude }}</el-descriptions-item
          ><el-descriptions-item label="联系方式">{{
            detail.order.contact
          }}</el-descriptions-item
          ><el-descriptions-item label="数量">{{
            detail.order.quantity
          }}</el-descriptions-item
          ><el-descriptions-item label="救助结果">{{
            detail.order.result || "尚未完成"
          }}</el-descriptions-item></el-descriptions
        >
        <div class="photos">
          <img v-for="src in photos" :key="src" :src="src" />
        </div>
        <div class="actions">
          <template v-if="detail.order.status === 'PENDING'"
            ><el-select v-model="priority"
              ><el-option
                v-for="(v, k) in priorities"
                :key="k"
                :value="k"
                :label="v" /></el-select
            ><el-button type="primary" :disabled="busy" @click="act('APPROVE')"
              >审核通过</el-button
            ><el-button :disabled="busy" @click="act('REJECT')"
              >驳回</el-button
            ></template
          ><template v-if="detail.order.status === 'WAITING'"
            ><el-select v-model="volunteerId" placeholder="选择可接单志愿者"
              ><el-option
                v-for="v in volunteers"
                :key="v.id"
                :value="v.id"
                :label="v.name + ' / ' + (v.area || '未填写区域')" /></el-select
            ><el-button
              type="primary"
              :disabled="busy || !volunteerId"
              @click="act('ASSIGN')"
              >确认派单</el-button
            ></template
          ><el-button
            v-if="['ASSIGNED', 'ACCEPTED'].includes(detail.order.status)"
            :disabled="busy"
            @click="act('UNASSIGN')"
            >撤回并重新调度</el-button
          ><el-button
            v-if="
              !['COMPLETED', 'CANCELLED', 'REJECTED'].includes(
                detail.order.status,
              )
            "
            :disabled="busy"
            type="danger"
            plain
            @click="act('CANCEL')"
            >取消工单</el-button
          >
        </div>
        <h3>处理时间线</h3>
        <el-timeline
          ><el-timeline-item
            v-for="e in detail.events"
            :key="e.id"
            :timestamp="date(e.createdAt)"
            ><strong>{{ actions[e.action] || e.action }}</strong>
            <p>{{ e.note || "状态已更新" }}</p></el-timeline-item
          ></el-timeline
        >
      </div></el-drawer
    >
  </div>
</template>
<script>
import api from "./api";
import * as echarts from "echarts";
import Settings from "./Settings.vue";
export default {
  components: { Settings },
  data() {
    return {
      user: null,
      auth: { username: "admin", password: "" },
      busy: false,
      loading: false,
      tab: "dashboard",
      menus: [
        { id: "dashboard", name: "数据工作台", icon: "el-icon-data-analysis" },
        { id: "orders", name: "救助工单", icon: "el-icon-document" },
        { id: "users", name: "用户与志愿者", icon: "el-icon-user" },
        { id: "messages", name: "消息中心", icon: "el-icon-bell" },
        { id: "settings", name: "系统配置", icon: "el-icon-setting" },
      ],
      states: {
        PENDING: "待审核",
        WAITING: "待领取 / 派单",
        ASSIGNED: "待接单",
        ACCEPTED: "已接单",
        RESCUING: "救助中",
        COMPLETED: "已完成",
        REJECTED: "已驳回",
        CANCELLED: "已取消",
      },
      priorities: { NORMAL: "一般", URGENT: "紧急", CRITICAL: "危急" },
      roles: { ADMIN: "管理员", CITIZEN: "市民", VOLUNTEER: "志愿者" },
      applications: {
        NONE: "未申请",
        PENDING: "待审核",
        APPROVED: "已通过",
        REJECTED: "已驳回",
      },
      actions: {
        REPORT: "提交线索",
        CLAIM: "志愿者自主接单",
        APPROVE: "审核通过",
        REJECT: "审核驳回",
        ASSIGN: "派单",
        ACCEPT: "接单",
        DECLINE: "拒单",
        UNASSIGN: "撤回派单",
        START: "开始救助",
        COMPLETE: "救助完成",
        CANCEL: "取消工单",
        PROGRESS: "处理进展",
      },
      stats: {},
      orders: [],
      users: [],
      messages: [],
      keyword: "",
      status: "",
      drawer: false,
      detail: {},
      priority: "NORMAL",
      volunteerId: null,
      photos: [],
      charts: [],
    };
  },
  computed: {
    currentTitle() {
      return this.menus.find((x) => x.id === this.tab).name;
    },
    unread() {
      return this.messages.filter((x) => !x.isRead).length;
    },
    volunteers() {
      return this.users.filter(
        (x) => x.role === "VOLUNTEER" && x.available && x.enabled,
      );
    },
    metrics() {
      return [
        {
          label: "累计救助线索",
          value: this.stats.total || 0,
          hint: "每一条线索都值得被看见",
        },
        {
          label: "待审核线索",
          value: this.stats.pending || 0,
          hint: "及时审核，开始救助",
        },
        {
          label: "执行中任务",
          value: this.stats.active || 0,
          hint: "志愿者正在行动",
        },
        {
          label: "已完成救助",
          value: this.stats.completed || 0,
          hint: "温暖抵达的次数",
        },
      ];
    },
  },
  async mounted() {
    this.onLogout = () => {
      this.user = null;
      this.clearCharts();
    };
    window.addEventListener("rescue-logout", this.onLogout);
    window.addEventListener("resize", this.resize);
    if (localStorage.getItem("rescue_token")) {
      try {
        let u = await api.get("/me");
        if (u.role === "ADMIN") {
          this.user = u;
          await this.switchTab("dashboard");
          await this.loadMessages();
        } else this.onLogout();
      } catch {}
    }
    this.timer = setInterval(() => {
      if (this.user) this.loadMessages();
    }, 10000);
  },
  beforeDestroy() {
    clearInterval(this.timer);
    this.clearCharts();
    window.removeEventListener("resize", this.resize);
    window.removeEventListener("rescue-logout", this.onLogout);
  },
  methods: {
    date(s) {
      return s ? s.replace("T", " ").slice(0, 16) : "";
    },
    color(s) {
      return s === "COMPLETED"
        ? "success"
        : s === "PENDING"
          ? "warning"
          : s === "REJECTED" || s === "CANCELLED"
            ? "info"
            : "";
    },
    async login() {
      this.busy = true;
      try {
        const r = await api.post("/auth/login", this.auth);
        if (r.user.role !== "ADMIN") {
          this.$message.error("请使用管理员账号");
          return;
        }
        localStorage.setItem("rescue_token", r.token);
        this.user = r.user;
        await this.switchTab("dashboard");
        await this.loadMessages();
      } catch {
      } finally {
        this.busy = false;
      }
    },
    async logout() {
      try {
        await api.post("/auth/logout");
      } finally {
        localStorage.removeItem("rescue_token");
        this.user = null;
        this.clearCharts();
      }
    },
    clearCharts() {
      this.charts.forEach((x) => x.dispose());
      this.charts = [];
    },
    resize() {
      this.charts.forEach((x) => x.resize());
    },
    async switchTab(t) {
      this.clearCharts();
      this.tab = t;
      try {
        if (t === "dashboard") {
          this.stats = await api.get("/admin/stats");
          await this.$nextTick();
          this.renderCharts();
        }
        if (t === "orders") await this.loadOrders();
        if (t === "users") await this.loadUsers();
        if (t === "messages") await this.loadMessages();
      } catch {}
    },
    async deleteOrder(order) {
      if (!["COMPLETED", "REJECTED", "CANCELLED"].includes(order.status)) {
        this.$message.warning("请先进入查看处理，取消未结束的工单，再删除。");
        return;
      }
      try {
        await this.$confirm("将永久删除工单 #" + order.id + " 及其消息、操作记录，删除后无法恢复。同现场其他工单保留。", "确认删除", { type: "warning", confirmButtonText: "确认删除", cancelButtonText: "取消" });
        this.busy = true;
        await api.delete("/admin/orders/" + order.id);
        if (this.detail?.order.id === order.id) this.drawer = false;
        this.$message.success("工单已删除");
        await this.loadOrders();
        await this.loadMessages();
      } catch {} finally { this.busy = false; }
    },
    async loadOrders() {
      this.loading = true;
      try {
        this.orders = await api.get("/orders", {
          params: { status: this.status, keyword: this.keyword },
        });
      } catch {
      } finally {
        this.loading = false;
      }
    },
    async loadUsers() {
      this.users = await api.get("/admin/users");
    },
    async loadMessages() {
      try {
        this.messages = await api.get("/messages");
      } catch {}
    },
    async readMessage(n) {
      await api.post("/messages/" + n.id + "/read");
      n.isRead = 1;
      if (n.orderId) await this.openOrder(n.orderId);
    },
    async openOrder(id) {
      this.photos.forEach((x) => URL.revokeObjectURL(x));
      this.photos = [];
      this.detail = await api.get("/orders/" + id);
      this.priority = this.detail.order.priority;
      this.volunteerId = null;
      await this.loadUsers();
      this.drawer = true;
      for (const path of [
        this.detail.order.photos,
        this.detail.order.resultPhotos,
      ]
        .filter(Boolean)
        .join(",")
        .split(",")
        .filter(Boolean)) {
        if (!path.startsWith("/api/uploads/")) continue;
        try {
          const blob = await api.get(path.replace("/api", ""), {
            responseType: "blob",
          });
          this.photos.push(URL.createObjectURL(blob));
        } catch {}
      }
    },
    async act(action) {
      let note = "";
      try {
        if (["REJECT", "UNASSIGN", "CANCEL"].includes(action)) {
          note = (
            await this.$prompt("请填写操作原因", "确认处理", {
              inputValidator: (v) => !!v?.trim() || "原因不能为空",
            })
          ).value;
        } else await this.$confirm("确认执行该操作？", "确认处理");
        this.busy = true;
        await api.post("/orders/" + this.detail.order.id + "/actions", {
          action,
          note,
          priority: this.priority,
          volunteerId: this.volunteerId,
        });
        this.$message.success("处理成功");
        await this.openOrder(this.detail.order.id);
        await this.loadOrders();
        await this.loadMessages();
      } catch {
      } finally {
        this.busy = false;
      }
    },
    async userAction(u, action) {
      try {
        let note = "";
        if (action === "REJECT")
          note = (
            await this.$prompt("填写驳回原因", "志愿者申请", {
              inputValidator: (v) => !!v?.trim() || "请填写原因",
            })
          ).value;
        else await this.$confirm("确认更新 " + u.name + " 的状态？", "确认");
        await api.post("/admin/users/" + u.id, { action, note });
        await this.loadUsers();
        this.$message.success("已更新");
      } catch {}
    },
    renderCharts() {
      const make = (ref, opt) => {
        if (!this.$refs[ref]) return;
        let c = echarts.init(this.$refs[ref]);
        c.setOption(opt);
        this.charts.push(c);
      };
      let trend = this.stats.trend || {};
      make("trend", {
        color: ["#25806b"],
        tooltip: { trigger: "axis" },
        grid: { left: 40, right: 20, bottom: 30, top: 25 },
        xAxis: { type: "category", data: Object.keys(trend) },
        yAxis: { type: "value", minInterval: 1 },
        series: [
          {
            type: "line",
            smooth: true,
            data: Object.values(trend),
            areaStyle: { color: "#e6f2ed" },
          },
        ],
      });
      make("animal", {
        color: ["#28836e", "#e4af63", "#8ca9ba"],
        tooltip: { trigger: "item" },
        legend: { bottom: 0 },
        series: [
          {
            type: "pie",
            radius: ["45%", "70%"],
            center: ["50%", "45%"],
            data: Object.entries(this.stats.animal || {}).map(
              ([name, value]) => ({ name, value }),
            ),
          },
        ],
      });
      make("statusChart", {
        color: ["#28836e"],
        tooltip: { trigger: "axis" },
        grid: { left: 40, right: 20, bottom: 30, top: 20 },
        xAxis: {
          type: "category",
          data: Object.keys(this.stats.status || {}).map((s) => this.states[s]),
        },
        yAxis: { type: "value", minInterval: 1 },
        series: [
          {
            type: "bar",
            barMaxWidth: 35,
            data: Object.values(this.stats.status || {}),
            itemStyle: { borderRadius: [5, 5, 0, 0] },
          },
        ],
      });
    },
  },
};
</script>
<style>
* {
  box-sizing: border-box;
}
body {
  margin: 0;
  color: #283c35;
  background: #f4f6f4;
  font-family: "Microsoft YaHei", Arial, sans-serif;
}
.el-button--primary {
  background: #287f69;
  border-color: #287f69;
}
.el-button--primary:hover {
  background: #369b82;
  border-color: #369b82;
}
.el-button--text {
  color: #287f69;
}
.layout {
  display: flex;
  min-height: 100vh;
}
aside {
  width: 230px;
  position: fixed;
  inset: 0 auto 0 0;
  background: #183f35;
  color: white;
  padding: 34px 20px;
}
.brand {
  font-weight: 700;
  font-size: 25px;
  letter-spacing: 2px;
}
.brand span {
  display: block;
  font-size: 11px;
  font-weight: 400;
  letter-spacing: 3px;
  margin: 12px 0;
  color: #b2c9c0;
}
.menu-label {
  font-size: 11px;
  color: #95b6aa;
  margin: 48px 16px 15px;
}
aside button {
  display: flex;
  align-items: center;
  width: 100%;
  border: 0;
  background: none;
  color: #c2d6cd;
  padding: 17px 18px;
  border-radius: 8px;
  margin-bottom: 7px;
  text-align: left;
  cursor: pointer;
  font-size: 14px;
}
aside button i {
  margin-right: 13px;
  font-size: 19px;
}
aside button.selected {
  background: #e6f1eb;
  color: #1d5b48;
  font-weight: 600;
}
aside b {
  margin-left: auto;
  background: #d89556;
  border-radius: 12px;
  padding: 2px 6px;
  color: white;
  font-size: 10px;
}
.side-note {
  position: absolute;
  bottom: 35px;
  font-size: 13px;
  line-height: 2;
  color: #afc8bd;
  padding: 15px;
}
.side-note span {
  display: block;
  font-size: 10px;
  letter-spacing: 2px;
  margin-top: 20px;
}
main {
  margin-left: 230px;
  padding: 30px 38px;
  flex: 1;
  min-width: 0;
}
header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 30px;
}
header h2 {
  font-size: 25px;
  margin: 12px 0 0;
}
.muted {
  color: #8b9992;
  font-size: 12px;
}
.username {
  margin: 0 18px;
  font-size: 13px;
}
.welcome {
  background: #e2ede5;
  display: flex;
  justify-content: space-between;
  align-items: center;
  border-radius: 14px;
  padding: 34px 38px;
  margin-bottom: 24px;
  overflow: hidden;
}
.welcome small {
  font-size: 10px;
  letter-spacing: 2px;
  color: #52806d;
}
.welcome h1 {
  font-size: 28px;
  margin: 15px 0;
}
.welcome p {
  color: #6c8377;
  font-size: 13px;
  margin-bottom: 24px;
}
.welcome-art {
  font-size: 130px;
  color: #72a28b;
  text-align: center;
  line-height: 1;
}
.welcome-art span {
  display: block;
  font-size: 9px;
  letter-spacing: 3px;
  margin-top: 20px;
}
.metrics {
  display: grid;
  grid-template-columns: repeat(4, 1fr);
  gap: 18px;
  margin-bottom: 24px;
}
.metrics > div {
  background: white;
  border: 1px solid #e4e9e4;
  border-radius: 10px;
  padding: 22px;
}
.metrics span {
  font-size: 13px;
  color: #788b7e;
}
.metrics strong {
  display: block;
  font-size: 34px;
  margin: 15px 0;
  color: #244c3c;
}
.metrics small {
  color: #9aa79e;
  font-size: 11px;
}
.charts {
  display: grid;
  grid-template-columns: 1.6fr 1fr;
  gap: 22px;
  margin-bottom: 22px;
}
.el-card {
  border-radius: 10px;
  border-color: #e4e9e4;
  box-shadow: none !important;
}
.el-card__header {
  font-size: 15px;
  font-weight: 600;
  border-color: #f1f3f0;
}
.el-card__header small {
  float: right;
  font-weight: 400;
  font-size: 11px;
  color: #8a9a90;
}
.chart {
  height: 265px;
}
.chart.short {
  height: 210px;
}
.section-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 22px;
}
.section-heading h3 {
  margin: 0 0 10px;
}
.section-heading p {
  font-size: 13px;
  color: #899a8e;
  margin: 0;
}
.filters {
  display: flex;
  gap: 12px;
  margin-bottom: 24px;
}
.filters > .el-input {
  width: 300px;
}
.el-table th {
  background: #f5f8f5 !important;
}
.el-table td {
  padding: 20px 0;
}
.message {
  display: flex;
  align-items: center;
  gap: 18px;
  padding: 20px 6px;
  border-bottom: 1px solid #edf0ec;
  cursor: pointer;
}
.message strong {
  font-size: 14px;
}
.message p {
  font-size: 12px;
  color: #8a968e;
}
.message time {
  margin-left: auto;
  color: #95a098;
  font-size: 12px;
}
.dot {
  width: 8px;
  height: 8px;
  border-radius: 50%;
  background: #dca459;
}
.dot.read {
  background: #dfe5df;
}
.detail {
  padding: 0 28px 30px;
}
.detail-heading {
  display: flex;
  align-items: center;
  justify-content: space-between;
}
.detail h2 {
  font-size: 19px;
}
.actions {
  display: flex;
  gap: 10px;
  flex-wrap: wrap;
  margin: 24px 0;
}
.actions .el-select {
  width: 230px;
}
.photos img {
  width: 130px;
  height: 110px;
  object-fit: cover;
  border-radius: 8px;
  margin: 15px 10px 0 0;
}
.el-drawer__body {
  overflow: auto;
}
footer {
  text-align: center;
  color: #a4afa7;
  font-size: 11px;
  padding: 30px 0 0;
}
.login {
  display: flex;
  min-height: 100vh;
  background: #eff3ee;
  align-items: center;
  justify-content: space-around;
  padding: 60px;
}
.login-story {
  width: 50%;
  color: #244c3c;
}
.login-story h1 {
  font-size: 42px;
  line-height: 1.6;
  margin-top: 60px;
}
.login-story p {
  color: #809387;
}
.orbit {
  font-size: 140px;
  color: #7ca68b;
}
.orbit span {
  display: block;
  font-size: 12px;
  letter-spacing: 3px;
}
.login-card {
  width: 380px;
  padding: 25px;
}
.login-card small {
  font-size: 10px;
  letter-spacing: 2px;
  color: #799384;
}
.login-card p {
  color: #8b9990;
  font-size: 12px;
  margin-bottom: 30px;
}
.login-card .el-button {
  width: 100%;
}
.login-card .muted {
  margin-top: 25px;
  margin-bottom: 0;
}
@media (max-width: 1000px) {
  aside {
    width: 190px;
  }
  main {
    margin-left: 190px;
    padding: 24px;
  }
  .metrics {
    grid-template-columns: repeat(2, 1fr);
  }
  .welcome-art {
    display: none;
  }
  .charts {
    grid-template-columns: 1fr;
  }
  .login-story h1 {
    font-size: 30px;
  }
}
</style>
