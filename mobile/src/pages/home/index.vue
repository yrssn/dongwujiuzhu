<template>
  <view class="page"
    ><view class="row"
      ><view class="brand">◈ 守护</view
      ><text class="eyebrow">PAW RESCUE</text></view
    ><view class="hero"
      ><view class="eyebrow">EVERY LIFE MATTERS</view
      ><view class="title">小小的行动，<br />大大的守护。</view
      ><view class="subtitle"
        >发现需要帮助的流浪动物？<br />让我们一起，把关心送到它身边。</view
      ><button class="primary" @click="report">＋ 上报救助线索</button
      ><view class="heart">♡</view></view
    ><view class="row"
      ><view class="section-title">我的救助足迹</view
      ><text class="link" @click="orders">查看全部 →</text></view
    ><view class="numbers"
      ><view
        ><text class="count">{{ items.length }}</text
        ><text>上报线索</text></view
      ><view
        ><text class="count">{{
          items.filter((x) => x.status === "COMPLETED").length
        }}</text
        ><text>已完成救助</text></view
      ></view
    ><view class="card guide"
      ><view class="order-title">发现 · 上报 · 接力救助</view
      ><view class="subtitle"
        >拍摄现场照片，记录准确位置，描述动物情况。审核通过后，由志愿者接力处理。</view
      ></view
    ><view class="section-title">最近上报</view
    ><view
      class="card"
      v-for="o in items.slice(0, 3)"
      :key="o.id"
      @click="detail(o.id)"
      ><view class="row"
        ><text class="order-title">{{ o.animal }} · {{ o.quantity }} 只</text
        ><text class="badge">{{ states[o.status] }}</text></view
      ><view class="order-address">⌖ {{ o.address }}</view
      ><text class="muted">{{ date(o.createdAt) }}</text></view
    ><view v-if="!items.length" class="empty"
      >每一份善意，都可以从一条线索开始。</view
    ><view class="hint"
      >遇到受伤或具有攻击性的动物，请保持安全距离，等待有经验的救助人员处理。</view
    ></view
  >
</template>
<script>
import { request, token, ensureLogin, states, date } from "../../api";
export default {
  data() {
    return { items: [], states };
  },
  onShow() {
    this.load();
  },
  methods: {
    date,
    async load() {
      if (!token()) {
        this.items = [];
        return;
      }
      try {
        this.items = await request("/orders");
      } catch {}
    },
    report() {
      if (ensureLogin()) uni.navigateTo({ url: "/pages/report/index" });
    },
    orders() {
      uni.switchTab({ url: "/pages/orders/index" });
    },
    detail(id) {
      uni.navigateTo({ url: "/pages/detail/index?id=" + id });
    },
  },
};
</script>
<style>
.hero {
  position: relative;
  background: #e1eddf;
  padding: 38rpx;
  border-radius: 28rpx;
  margin-top: 35rpx;
  overflow: hidden;
}
.hero .title {
  font-size: 51rpx;
}
.hero .primary {
  width: 360rpx;
  margin: 32rpx 0 0;
}
.heart {
  position: absolute;
  right: 22rpx;
  top: 75rpx;
  font-size: 180rpx;
  color: #adc9a8;
  z-index: 0;
}
.hero .title,
.hero .subtitle,
.hero button {
  position: relative;
  z-index: 1;
}
.numbers {
  display: flex;
  gap: 25rpx;
}
.numbers > view {
  width: 50%;
  background: white;
  border-radius: 20rpx;
  padding: 28rpx;
  border: 1px solid #e8ede5;
}
.numbers .count {
  display: block;
  font-size: 55rpx;
  color: #357052;
}
.numbers text {
  font-size: 24rpx;
  color: #91a18d;
}
.guide .subtitle {
  margin-top: 18rpx;
}
</style>
