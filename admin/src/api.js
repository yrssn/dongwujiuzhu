import axios from "axios";
import { Message } from "element-ui";
const api = axios.create({ baseURL: "/api", timeout: 20000 });
api.interceptors.request.use((c) => {
  c.headers.Authorization = "Bearer " + localStorage.getItem("rescue_token");
  return c;
});
api.interceptors.response.use(
  (r) => r.data,
  (e) => {
    if (e.response?.status === 401) {
      localStorage.removeItem("rescue_token");
      window.dispatchEvent(new Event("rescue-logout"));
    }
    Message.error(e.response?.data?.message || "网络请求失败");
    return Promise.reject(e);
  },
);
export default api;
