import { request } from "./api";

async function config() {
  const c = await request("/config/client");
  if (!c.mapEnabled) throw new Error("管理员尚未启用地图，请手动填写地址");
  return c;
}
function tip(e) {
  uni.showToast({
    title: e.message || "地图服务不可用，请手动填写地址",
    icon: "none",
  });
}
function openPicker(params = {}) {
  uni.navigateTo({
    url:
      "/pages/map/index?" +
      Object.entries(params)
        .map(([k, v]) => encodeURIComponent(k) + "=" + encodeURIComponent(v))
        .join("&"),
  });
}
export async function chooseRescueLocation() {
  try {
    await config();
    // #ifdef H5
    openPicker();
    // #endif
    // #ifndef H5
    uni.chooseLocation({
      success: (r) =>
        uni.$emit("rescue-location", {
          latitude: r.latitude,
          longitude: r.longitude,
          address: (r.address || "") + " " + (r.name || ""),
        }),
      fail: () => tip(new Error("地图不可用，可手动填写位置")),
    });
    // #endif
  } catch (e) {
    tip(e);
  }
}
export async function locateRescue() {
  try {
    await config();
    // #ifdef H5
    if (!navigator.geolocation)
      throw new Error("浏览器不支持定位，请使用地图选点");
    navigator.geolocation.getCurrentPosition(
      (p) =>
        openPicker({
          lat: p.coords.latitude,
          lng: p.coords.longitude,
          coordtype: 1,
        }),
      () => tip(new Error("定位失败，请授权定位或手动选点")),
      { enableHighAccuracy: true, timeout: 10000 },
    );
    // #endif
    // #ifndef H5
    uni.getLocation({
      type: "gcj02",
      success: (r) =>
        uni.$emit("rescue-location", {
          latitude: r.latitude,
          longitude: r.longitude,
        }),
      fail: () => tip(new Error("定位失败，请手动填写地址")),
    });
    // #endif
  } catch (e) {
    tip(e);
  }
}
export async function showRescueLocation(order) {
  try {
    await config();
    // #ifdef H5
    openPicker({
      lat: order.latitude,
      lng: order.longitude,
      coordtype: 5,
      view: 1,
    });
    // #endif
    // #ifndef H5
    uni.openLocation({
      latitude: order.latitude,
      longitude: order.longitude,
      name: order.animal + "救助现场",
      address: order.address,
      fail: () => tip(new Error("地图打开失败，请参考地址")),
    });
    // #endif
  } catch (e) {
    tip(e);
  }
}
