<template>
  <view class="page"
    ><view class="eyebrow">REPORT A RESCUE</view
    ><view class="title">记录它的求助</view
    ><view class="subtitle">清晰的照片与准确的位置，能让救助更快抵达。</view
    ><view class="card"
      ><view class="label">现场照片</view
      ><view
        ><image
          v-for="p in previews"
          :key="p"
          :src="p"
          class="photo"
          mode="aspectFill" /></view
      ><button
        :disabled="busy || uploading || photos.length >= 3"
        @click="addPhoto"
      >
        {{ uploading ? "正在上传…" : "＋ 添加照片（最多 3 张）" }}</button
      ><picker
        v-if="photos.length"
        :range="photos.map((_, i) => '第 ' + (i + 1) + ' 张照片')"
        @change="photoIndex = Number($event.detail.value)"
      >
        <view class="picker">识别第 {{ photoIndex + 1 }} 张照片 ▾</view>
      </picker>
      <button
        v-if="photos.length"
        :disabled="recognizing || busy"
        :loading="recognizing"
        @click="recognize"
      >
        AI 辅助识别动物明细
      </button>
      <view class="hint" v-if="aiMessage">{{ aiMessage }}</view>
      <view class="label">动物明细 *</view>
      <view class="hint"
        >每项生成一单。可将多只同类动物拆成多项，让志愿者分别领取；同一动物的多张照片不要重复计数。</view
      >
      <view v-for="(item, i) in details" :key="i" class="animal-item">
        <view class="row"
          ><text>第 {{ i + 1 }} 单</text
          ><text
            v-if="details.length > 1"
            class="link"
            @click="details.splice(i, 1)"
            >删除</text
          ></view
        >
        <picker
          :range="animals"
          @change="item.animal = animals[$event.detail.value]"
          ><view class="picker">{{ item.animal }} ▾</view></picker
        >
        <view class="label">数量（只）</view
        ><input v-model="item.quantity" type="number" />
      </view>
      <button
        :disabled="details.length >= 20 || busy"
        @click="details.push({ animal: '猫', quantity: 1 })"
      >
        ＋ 添加一项动物
      </button>
      <view class="label">现场情况 *</view
      ><textarea
        v-model="form.description"
        maxlength="1500"
        placeholder="描述动物外观、伤情、周边环境等" /><view class="label"
        >救助地点 *</view
      ><button @click="locate">⌖ 获取当前位置</button
      ><button @click="chooseLocation">地图选点</button
      ><input
        v-model="form.address"
        placeholder="请补充详细地址与附近地标" /><view
        class="row"
        style="margin-top: 16rpx"
        ><input
          v-model="form.latitude"
          type="digit"
          placeholder="纬度（可选）" /><input
          v-model="form.longitude"
          type="digit"
          placeholder="经度（可选）" /></view
      ><view class="hint">定位或地图不可用时，可手动填写准确地址与坐标。</view
      ><view class="label">联系方式 *</view
      ><input v-model="form.contact" placeholder="手机号或其他联系方法" /></view
    ><button
      class="primary"
      :loading="busy"
      :disabled="busy || uploading || recognizing"
      @click="submit"
    >
      提交救助线索
    </button></view
  >
</template>
<script>
import {
  request,
  upload,
  choosePhoto,
  cachedUser,
  ensureLogin,
} from "../../api";
import { chooseRescueLocation, locateRescue } from "../../maps";
export default {
  data() {
    return {
      form: {
        description: "",
        address: "",
        latitude: "",
        longitude: "",
        contact: "",
      },
      details: [{ animal: "猫", quantity: 1 }],
      photoIndex: 0,
      recognizing: false,
      animals: ["猫", "狗", "鸟", "其他"],
      photos: [],
      previews: [],
      busy: false,
      uploading: false,
      aiMessage: "",
    };
  },
  onLoad() {
    ensureLogin();
    uni.$on("rescue-location", this.receiveLocation);
    this.form.contact = cachedUser()?.phone || "";
  },
  onUnload() {
    uni.$off("rescue-location", this.receiveLocation);
  },
  methods: {
    receiveLocation(location) {
      this.form.latitude = location.latitude;
      this.form.longitude = location.longitude;
      if (location.address) this.form.address = location.address;
    },
    async addPhoto() {
      this.uploading = true;
      try {
        const p = await choosePhoto();
        const url = await upload(p);
        this.photos.push(url);
        this.previews.push(p);
      } catch {
      } finally {
        this.uploading = false;
      }
    },
    async recognize() {
      if (this.recognizing || this.busy) return;
      this.recognizing = true;
      try {
        const r = await request("/recognize", "POST", {
          url: this.photos[this.photoIndex],
        });
        if (r.available) {
          const rows = r.animals || [{ animal: r.animal, quantity: 1 }];
          const summary = rows
            .map((x) => x.animal + " " + x.quantity + " 只")
            .join("、");
          const confirmed = await new Promise((resolve) =>
            uni.showModal({
              title: "确认识别结果",
              content:
                summary + "。是否用此结果替换当前动物明细？请核对种类和数量。",
              success: (r) => resolve(r.confirm),
              fail: () => resolve(false),
            }),
          );
          if (confirmed) {
            this.details = rows.map((x) => ({
              animal: x.animal,
              quantity: x.quantity,
            }));
            this.aiMessage =
              "已填入：" + summary + "。请人工确认，数量可修改。";
          }
        } else this.aiMessage = r.message;
      } catch {
      } finally {
        this.recognizing = false;
      }
    },
    locate: locateRescue,
    chooseLocation: chooseRescueLocation,
    async submit() {
      if (this.busy || this.uploading || this.recognizing) return;
      if (
        this.details.some(
          (x) =>
            !Number.isInteger(Number(x.quantity)) ||
            Number(x.quantity) < 1 ||
            Number(x.quantity) > 100,
        )
      )
        return uni.showToast({
          title: "每项数量须为1至100的整数",
          icon: "none",
        });
      if (
        !this.form.description.trim() ||
        !this.form.address.trim() ||
        !this.form.contact.trim()
      )
        return uni.showToast({
          title: "请填写现场情况、地址和联系方式",
          icon: "none",
        });
      this.busy = true;
      try {
        const r = await request("/reports", "POST", {
          ...this.form,
          animals: this.details.map((x) => ({
            animal: x.animal,
            quantity: Number(x.quantity),
          })),
          latitude:
            this.form.latitude === "" ? null : Number(this.form.latitude),
          longitude:
            this.form.longitude === "" ? null : Number(this.form.longitude),
          photos: this.photos.join(","),
        });
        await new Promise((resolve) =>
          uni.showModal({
            title: "上报成功",
            content:
              "已生成 " +
              r.orders.length +
              " 个待审核工单，审核后志愿者可分别领取。",
            showCancel: false,
            success: resolve,
            fail: resolve,
          }),
        );
        uni.setStorageSync("rescue_orders_scope", "mine");
        uni.switchTab({ url: "/pages/orders/index" });
      } catch {
      } finally {
        this.busy = false;
      }
    },
  },
};
</script>

<style scoped>
.animal-item {
  padding: 24rpx 0;
  border-bottom: 1px solid #e1e9e1;
  margin-bottom: 24rpx;
}
</style>
