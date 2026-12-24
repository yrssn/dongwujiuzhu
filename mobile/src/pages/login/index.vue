<template>
  <view class="page login"
    ><view class="brand">◈ 守护</view
    ><view class="title">让善意，<br />成为一次行动。</view
    ><view class="subtitle">加入流浪动物救助协作</view
    ><view class="card"
      ><view class="section-title">{{
        register ? "创建账号" : "欢迎回来"
      }}</view
      ><view class="label">账号</view
      ><input v-model="form.username" placeholder="字母、数字或下划线" /><view
        class="label"
        >密码</view
      ><input
        v-model="form.password"
        password
        placeholder="至少 8 位"
      /><template v-if="register"
        ><view class="label">姓名</view
        ><input v-model="form.name" placeholder="如何称呼你" /><view
          class="label"
          >手机号</view
        ><input v-model="form.phone" placeholder="联系号码" /></template
      ><button class="primary" :loading="busy" :disabled="busy" @click="submit">
        {{ register ? "注册并登录" : "登录" }}</button
      ><view class="link" @click="register = !register">{{
        register ? "已有账号，去登录" : "还没有账号？立即注册"
      }}</view></view
    ><view class="hint"
      >本地演示账号：citizen / volunteer<br />演示密码：Rescue123!</view
    ></view
  >
</template>
<script>
import { request, saveUser } from "../../api";
export default {
  data() {
    return {
      form: { username: "", password: "", name: "", phone: "" },
      register: false,
      busy: false,
    };
  },
  methods: {
    async submit() {
      if (!this.form.username || !this.form.password)
        return uni.showToast({ title: "请填写账号和密码", icon: "none" });
      this.busy = true;
      try {
        if (this.register) await request("/auth/register", "POST", this.form);
        const r = await request("/auth/login", "POST", this.form);
        if (r.user.role === "ADMIN") {
          uni.showToast({ title: "请使用管理端登录", icon: "none" });
          return;
        }
        uni.setStorageSync("rescue_token", r.token);
        saveUser(r.user);
        uni.switchTab({ url: "/pages/home/index" });
      } catch {
      } finally {
        this.busy = false;
      }
    },
  },
};
</script>
<style>
.login {
  padding-top: 70rpx;
}
.login .title {
  font-size: 58rpx;
  margin-top: 55rpx;
}
.login .card {
  margin-top: 45rpx;
}
.login .section-title {
  margin-top: 0;
}
</style>
