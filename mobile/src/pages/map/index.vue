<template>
  <view class="map-page"
    ><view v-if="loading" class="empty">正在读取地图配置…</view
    ><view v-else-if="error" class="page"
      ><view class="card">{{ error }}</view
      ><button @click="back">返回填写地址</button></view
    >
    <!-- #ifdef H5 -->
    <iframe
      v-else
      ref="mapFrame"
      :src="url"
      title="腾讯地图选点"
      class="map-frame"
      allow="geolocation"
      referrerpolicy="strict-origin-when-cross-origin"
    />
    <!-- #endif -->
    <view v-if="!loading && !error" class="map-help">{{
      viewOnly
        ? "查看工单位置，点击返回退出地图"
        : "搜索或拖动地图，确认地点后自动返回上报表单"
    }}</view></view
  >
</template>
<script>
import { request } from "../../api";
export default {
  data() {
    return { url: "", error: "", loading: true, viewOnly: false };
  },
  async onLoad(q) {
    this.viewOnly = q.view === "1";
    try {
      const c = await request("/config/client");
      if (!c.mapEnabled || !c.mapKey)
        throw new Error("管理员尚未配置地图，请返回手动填写地址。");
      this.url =
        "https://apis.map.qq.com/tools/locpicker?search=1&type=1&key=" +
        encodeURIComponent(c.mapKey) +
        "&referer=" +
        encodeURIComponent(c.mapReferer);
      if (q.lat !== undefined && q.lng !== undefined) {
        let lat = Number(q.lat),
          lng = Number(q.lng);
        if (
          Number.isFinite(lat) &&
          Number.isFinite(lng) &&
          Math.abs(lat) <= 90 &&
          Math.abs(lng) <= 180
        )
          this.url +=
            "&coord=" +
            lat +
            "," +
            lng +
            "&coordtype=" +
            (q.coordtype === "1" ? "1" : "5");
      }
      // #ifdef H5
      window.addEventListener("message", this.receiveLocation);
      // #endif
    } catch (e) {
      this.error = e.message || "读取地图配置失败";
    } finally {
      this.loading = false;
    }
  },
  onUnload() {
    // #ifdef H5
    window.removeEventListener("message", this.receiveLocation);
    // #endif
  },
  methods: {
    back() {
      uni.navigateBack();
    },
    receiveLocation(event) {
      // #ifdef H5
      const frame = this.$refs.mapFrame;
      const loc = event.data;
      if (
        !["https://apis.map.qq.com", "https://mapapi.qq.com"].includes(event.origin) ||
        !frame ||
        event.source !== frame.contentWindow ||
        loc?.module !== "locationPicker"
      )
        return;
      const lat = Number(loc.latlng?.lat),
        lng = Number(loc.latlng?.lng);
      if (
        !Number.isFinite(lat) ||
        !Number.isFinite(lng) ||
        Math.abs(lat) > 90 ||
        Math.abs(lng) > 180
      )
        return;
      if (!this.viewOnly)
        uni.$emit("rescue-location", {
          latitude: lat,
          longitude: lng,
          address: [loc.poiaddress, loc.poiname]
            .filter((v) => typeof v === "string")
            .join(" ")
            .slice(0, 300),
        });
      uni.navigateBack();
      // #endif
    },
  },
};
</script>
<style>
.map-page {
  height: calc(100vh - 44px);
  display: flex;
  flex-direction: column;
}
.map-frame {
  width: 100%;
  flex: 1;
  border: 0;
}
.map-help {
  padding: 24rpx;
  background: #fff;
  font-size: 24rpx;
  color: #66806c;
}
</style>
