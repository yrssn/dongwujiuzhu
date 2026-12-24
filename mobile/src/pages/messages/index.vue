<template>
  <view class="page"
    ><view class="eyebrow">NOTIFICATIONS</view
    ><view class="title">消息中心</view
    ><view class="subtitle">{{ unread }} 条未读 · 每 10 秒更新</view
    ><view class="card" v-for="n in items" :key="n.id" @click="open(n)"
      ><view class="row"
        ><text class="order-title">{{ n.title }}</text
        ><text v-if="!n.isRead" class="badge">未读</text></view
      ><view class="order-address">{{ n.content }}</view
      ><text class="muted">{{ date(n.createdAt) }}</text></view
    ><view class="empty" v-if="!items.length">暂无消息</view
    ><button v-if="!logged" @click="login">登录后查看</button></view
  >
</template>
<script>
import { request, token, ensureLogin, date } from "../../api";
export default {
  data() {
    return { items: [], logged: false, timer: null };
  },
  computed: {
    unread() {
      return this.items.filter((x) => !x.isRead).length;
    },
  },
  onShow() {
    this.logged = !!token();
    this.load();
    clearInterval(this.timer);
    this.timer = setInterval(() => this.load(), 10000);
  },
  onHide() {
    clearInterval(this.timer);
  },
  onUnload() {
    clearInterval(this.timer);
  },
  methods: {
    date,
    login: ensureLogin,
    async load() {
      if (!token()) {
        this.items = [];
        return;
      }
      try {
        this.items = await request("/messages");
        const n = this.items.filter((x) => !x.isRead).length;
        if (n)
          uni.setTabBarBadge({ index: 2, text: n > 99 ? "99+" : String(n) });
        else uni.removeTabBarBadge({ index: 2 });
      } catch {}
    },
    async open(n) {
      try {
        await request("/messages/" + n.id + "/read", "POST");
        n.isRead = 1;
        if (n.orderId)
          uni.navigateTo({ url: "/pages/detail/index?id=" + n.orderId });
      } catch {}
    },
  },
};
</script>
