<template>
  <view class="page" v-if="order"
    ><view class="row"
      ><text class="eyebrow">RESCUE #{{ order.id }}</text
      ><text class="badge">{{ states[order.status] }}</text></view
    ><view class="title">{{ order.animal }}的救助记录</view
    ><view v-if="order.groupId" class="hint"
      >同现场 {{ order.groupId.slice(0, 8) }} · 共
      {{ order.groupSize }} 单。本单独立记录救助进度。</view
    ><view class="card"
      ><view class="order-title">现场信息</view
      ><view class="order-address">{{ order.description }}</view
      ><view
        ><image
          v-for="p in photos"
          :key="p"
          :src="p"
          class="photo"
          mode="aspectFill"
          @click="preview(p)" /></view
      ><view class="divider" /><view class="label">⌖ {{ order.address }}</view
      ><button
        v-if="order.latitude !== null && order.longitude !== null"
        @click="navigate"
      >
        在地图中查看</button
      ><view class="label">数量：{{ order.quantity }} 只</view
      ><view class="label">联系方式：{{ order.contact }}</view
      ><view class="muted">上报于 {{ date(order.createdAt) }}</view></view
    ><view class="card" v-if="allowed.length"
      ><view class="order-title">处理任务</view
      ><textarea
        style="margin-top: 24rpx"
        v-model="note"
        placeholder="填写处理进展、救助结果或原因"
      /><template v-if="order.status === 'RESCUING'"
        ><view
          ><image
            v-for="p in resultPreviews"
            :key="p"
            :src="p"
            class="photo"
            mode="aspectFill" /></view
        ><button
          :disabled="uploading || resultPhotos.length >= 3"
          @click="addResult"
        >
          上传救助结果照片
        </button></template
      ><button
        v-for="a in allowed"
        :key="a.action"
        :class="
          a.action === 'CANCEL' || a.action === 'DECLINE' ? 'danger' : 'primary'
        "
        :loading="busy"
        :disabled="busy || uploading"
        @click="act(a.action)"
      >
        {{ a.label }}
      </button></view
    ><view class="card" v-if="order.result"
      ><view class="order-title">救助结果</view
      ><view class="order-address">{{ order.result }}</view></view
    ><view class="section-title">救助时间线</view
    ><view class="event" v-for="e in events" :key="e.id"
      ><view class="row"
        ><text>{{ actions[e.action] || e.action }}</text
        ><text class="muted">{{ date(e.createdAt) }}</text></view
      ><view class="subtitle">{{ e.note || "状态已更新" }}</view></view
    ></view
  >
</template>
<script>
import {
  request,
  cachedUser,
  imageSource,
  upload,
  choosePhoto,
  states,
  date,
} from "../../api";
import { showRescueLocation } from "../../maps";
export default {
  data() {
    return {
      id: null,
      order: null,
      events: [],
      photos: [],
      user: null,
      states,
      note: "",
      busy: false,
      uploading: false,
      resultPhotos: [],
      resultPreviews: [],
      actions: {
        REPORT: "提交线索",
        CLAIM: "志愿者自主接单",
        APPROVE: "审核通过",
        REJECT: "审核驳回",
        ASSIGN: "指派志愿者",
        ACCEPT: "志愿者接单",
        DECLINE: "志愿者拒单",
        UNASSIGN: "撤回派单",
        START: "开始救助",
        COMPLETE: "救助完成",
        CANCEL: "取消工单",
        PROGRESS: "处理进展",
      },
    };
  },
  computed: {
    allowed() {
      if (!this.order || !this.user) return [];
      let list = [];
      if (
        this.user.id === this.order.reporterId &&
        this.order.status === "PENDING"
      )
        list.push({ action: "CANCEL", label: "撤回上报" });
      if (this.user.id === this.order.volunteerId) {
        if (this.order.status === "ASSIGNED")
          list.push(
            { action: "ACCEPT", label: "接受任务" },
            { action: "DECLINE", label: "拒绝任务" },
          );
        if (this.order.status === "ACCEPTED")
          list.push({ action: "START", label: "开始救助" });
        if (this.order.status === "RESCUING")
          list.push(
            { action: "PROGRESS", label: "记录进展 / 上报异常" },
            { action: "COMPLETE", label: "提交结果，完成救助" },
          );
      }
      return list;
    },
  },
  onLoad(q) {
    this.id = q.id;
    this.user = cachedUser();
    this.load();
  },
  methods: {
    date,
    async load() {
      try {
        const r = await request("/orders/" + this.id);
        this.order = r.order;
        this.events = r.events;
        this.photos = (
          await Promise.all(
            [r.order.photos, r.order.resultPhotos]
              .filter(Boolean)
              .join(",")
              .split(",")
              .filter(Boolean)
              .map(imageSource),
          )
        ).filter(Boolean);
      } catch {}
    },
    navigate() {
      showRescueLocation(this.order);
    },
    preview(p) {
      uni.previewImage({ current: p, urls: this.photos });
    },
    async addResult() {
      this.uploading = true;
      try {
        const p = await choosePhoto();
        const url = await upload(p);
        this.resultPhotos.push(url);
        this.resultPreviews.push(p);
      } catch {
      } finally {
        this.uploading = false;
      }
    },
    async act(action) {
      if (
        ["CANCEL", "DECLINE", "PROGRESS", "COMPLETE"].includes(action) &&
        !this.note.trim()
      )
        return uni.showToast({ title: "请填写处理结果或原因", icon: "none" });
      const confirmed = await new Promise((resolve) =>
        uni.showModal({
          title: "确认操作",
          content: "确认提交本次处理？",
          success: (r) => resolve(r.confirm),
          fail: () => resolve(false),
        }),
      );
      if (!confirmed) return;
      this.busy = true;
      try {
        await request("/orders/" + this.id + "/actions", "POST", {
          action,
          note: this.note,
          photos: this.resultPhotos.join(","),
        });
        this.note = "";
        this.resultPhotos = [];
        this.resultPreviews = [];
        await this.load();
        uni.showToast({ title: "处理成功" });
      } catch {
      } finally {
        this.busy = false;
      }
    },
  },
};
</script>
<style>
.event {
  border-left: 3rpx solid #adc9ad;
  margin-left: 10rpx;
  padding: 0 0 36rpx 28rpx;
}
.event .subtitle {
  margin-top: 15rpx;
}
</style>
