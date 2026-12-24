<template>
  <view class="page">
    <view class="eyebrow">RESCUE RECORDS</view>
    <view class="title">每一次行动，都有记录</view>
    <view class="row" v-if="user && user.role === 'VOLUNTEER'">
      <button
        :class="{ primary: scope === 'mine' }"
        :disabled="claiming"
        @click="change('mine')"
      >
        我的上报
      </button>
      <button
        :class="{ primary: scope === 'hall' }"
        :disabled="claiming"
        @click="change('hall')"
      >
        任务大厅
      </button>
      <button
        :class="{ primary: scope === 'tasks' }"
        :disabled="claiming"
        @click="change('tasks')"
      >
        我的任务
      </button>
    </view>
    <view v-if="scope === 'hall'" class="hint"
      >可选择一单或多单（最多20单）。同现场的各单独立接单和完成；领取后可查看联系方式。</view
    >
    <picker
      v-else
      :range="filters"
      range-key="label"
      @change="
        status = filters[$event.detail.value].value;
        load();
      "
    >
      <view class="picker">{{ states[status] || "全部状态" }} ▾</view>
    </picker>
    <button :disabled="loading || claiming" @click="load">
      {{ loading ? "加载中…" : "刷新列表" }}
    </button>
    <view
      class="card"
      :class="{ selected: selected.includes(o.id) }"
      v-for="o in items"
      :key="o.id"
      @click="scope === 'hall' ? toggle(o.id) : detail(o.id)"
    >
      <view class="row"
        ><text class="order-title"
          >{{
            scope === "hall" ? (selected.includes(o.id) ? "☑ " : "□ ") : ""
          }}#{{ o.id }} · {{ o.animal }} {{ o.quantity }}只</text
        ><text class="badge">{{ states[o.status] }}</text></view
      >
      <view v-if="o.groupId" class="hint"
        >同现场 {{ o.groupId.slice(0, 8) }} · 共 {{ o.groupSize }} 单</view
      >
      <view class="order-address">{{ o.address }}</view>
      <view v-if="scope === 'hall'" class="hint"
        >{{ priorities[o.priority] }} · {{ o.description }}</view
      >
      <view class="row"
        ><text class="muted">{{ date(o.createdAt) }}</text
        ><text class="link">{{
          scope === "hall" ? "点击选择" : "查看详情 →"
        }}</text></view
      >
    </view>
    <view class="empty" v-if="!items.length && !loading">{{
      scope === "hall" ? "暂无可领取工单" : "暂无工单记录"
    }}</view>
    <view v-if="scope === 'hall'" class="claim-bar">
      <button
        class="primary"
        :disabled="!selected.length || claiming || loading"
        :loading="claiming"
        @click="claim"
      >
        领取所选 {{ selected.length }} 单
      </button>
      <view class="hint">仅选择自己有能力完成的救助任务。</view>
    </view>
    <button v-if="!user" @click="login">登录后查看</button>
  </view>
</template>
<script>
import {
  request,
  cachedUser,
  ensureLogin,
  token,
  states,
  date,
} from "../../api";
export default {
  data() {
    return {
      user: null,
      items: [],
      scope: "mine",
      status: "",
      states,
      selected: [],
      claiming: false,
      loading: false,
      loadVersion: 0,
      priorities: { NORMAL: "普通", URGENT: "紧急", CRITICAL: "危急" },
      filters: [
        { value: "", label: "全部状态" },
        ...Object.entries(states).map(([value, label]) => ({ value, label })),
      ],
    };
  },
  onShow() {
    if (uni.getStorageSync("rescue_orders_scope") === "mine") {
      this.scope = "mine";
      this.status = "";
      uni.removeStorageSync("rescue_orders_scope");
    }
    this.user = cachedUser();
    if (token()) this.load();
    else {
      this.items = [];
      this.selected = [];
    }
  },
  methods: {
    date,
    login: ensureLogin,
    change(scope) {
      this.scope = scope;
      this.status = "";
      this.items = [];
      this.selected = [];
      this.load();
    },
    async load() {
      const version = ++this.loadVersion;
      this.loading = true;
      this.selected = [];
      try {
        const result = await request(
          this.scope === "hall"
            ? "/hall"
            : "/orders?scope=" + this.scope + "&status=" + this.status,
        );
        if (version === this.loadVersion) this.items = result;
      } catch {
        if (version === this.loadVersion) this.items = [];
      } finally {
        if (version === this.loadVersion) this.loading = false;
      }
    },
    toggle(id) {
      if (this.claiming || this.loading) return;
      if (this.selected.includes(id))
        this.selected = this.selected.filter((x) => x !== id);
      else if (this.selected.length < 20) this.selected.push(id);
      else uni.showToast({ title: "每次最多领取20单", icon: "none" });
    },
    async claim() {
      if (this.claiming || !this.selected.length) return;
      this.claiming = true;
      try {
        const ids = [...this.selected];
        const confirmed = await new Promise((resolve) =>
          uni.showModal({
            title: "确认接单",
            content:
              "确定领取这 " +
              ids.length +
              " 单？每单都需独立记录救助进展并完成。",
            success: (r) => resolve(r.confirm),
            fail: () => resolve(false),
          }),
        );
        if (!confirmed) return;
        await request("/hall/claim", "POST", { ids });
        uni.showToast({ title: "已领取 " + ids.length + " 单", icon: "none" });
        this.change("tasks");
      } catch {
        await this.load();
      } finally {
        this.claiming = false;
      }
    },
    detail(id) {
      uni.navigateTo({ url: "/pages/detail/index?id=" + id });
    },
  },
};
</script>
<style scoped>
.selected {
  border: 2px solid #285f50;
}
.claim-bar {
  position: sticky;
  bottom: 0;
  background: #f5f8f2;
  padding: 16rpx 0;
  z-index: 2;
}
.row button {
  font-size: 24rpx;
  padding: 0 12rpx;
}
</style>
