// H5 uses the Vite proxy. Set VITE_API_BASE to the HTTPS service URL for a device deployment.
let base = import.meta.env.VITE_API_BASE || "";
// #ifndef H5
base = import.meta.env.VITE_API_BASE || "http://127.0.0.1:8080";
// #endif
export const token = () => uni.getStorageSync("rescue_token");
export const cachedUser = () => uni.getStorageSync("rescue_user") || null;
export function saveUser(u) {
  uni.setStorageSync("rescue_user", u);
}
export function ensureLogin() {
  if (!token()) {
    uni.navigateTo({ url: "/pages/login/index" });
    return false;
  }
  return true;
}
export function request(path, method = "GET", data) {
  return new Promise((resolve, reject) =>
    uni.request({
      url: base + "/api" + path,
      timeout: path === "/recognize" ? 70000 : 20000,
      method,
      data,
      header: { Authorization: "Bearer " + token() },
      success(r) {
        if (r.statusCode >= 200 && r.statusCode < 300) resolve(r.data);
        else {
          if (r.statusCode === 401) {
            uni.removeStorageSync("rescue_token");
            uni.removeStorageSync("rescue_user");
          }
          uni.showToast({ title: r.data?.message || "请求失败", icon: "none" });
          reject(new Error(r.data?.message || "请求失败"));
        }
      },
      fail(e) {
        uni.showToast({ title: "连接失败，请检查服务地址", icon: "none" });
        reject(e);
      },
    }),
  );
}
export function upload(path) {
  return new Promise((resolve, reject) =>
    uni.uploadFile({
      url: base + "/api/uploads",
      filePath: path,
      name: "file",
      header: { Authorization: "Bearer " + token() },
      success(r) {
        try {
          const data = JSON.parse(r.data);
          if (r.statusCode !== 200) throw new Error(data.message);
          resolve(data.url);
        } catch (e) {
          uni.showToast({ title: e.message || "上传失败", icon: "none" });
          reject(e);
        }
      },
      fail: reject,
    }),
  );
}
export function imageSource(path) {
  return new Promise((resolve) => {
    if (!path?.startsWith("/api/uploads/")) return resolve("");
    uni.downloadFile({
      url: base + path,
      header: { Authorization: "Bearer " + token() },
      success: (r) => resolve(r.statusCode === 200 ? r.tempFilePath : ""),
      fail: () => resolve(""),
    });
  });
}
export const states = {
  PENDING: "待审核",
  WAITING: "待领取 / 派单",
  ASSIGNED: "待接单",
  ACCEPTED: "已接单",
  RESCUING: "救助中",
  COMPLETED: "已完成",
  REJECTED: "已驳回",
  CANCELLED: "已取消",
};
export const date = (s) => (s ? s.replace("T", " ").slice(0, 16) : "");
export function choosePhoto() {
  return new Promise((resolve, reject) =>
    uni.chooseImage({
      count: 1,
      sizeType: ["compressed"],
      success: (r) => resolve(r.tempFilePaths[0]),
      fail: reject,
    }),
  );
}
