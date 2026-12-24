<template>
  <view class="page"
    ><view class="eyebrow">MY PROFILE</view
    ><view class="title">让善意持续发生</view
    ><view v-if="!user" class="card"
      ><view class="subtitle">登录后上报线索或参与志愿救助</view
      ><button class="primary" @click="login">登录 / 注册</button></view
    ><template v-else
      ><view class="card"
        ><view class="row"
          ><text class="order-title">{{ user.name }}</text
          ><text class="badge">{{
            user.role === "VOLUNTEER" ? "志愿者" : "热心市民"
          }}</text></view
        ><view class="label">姓名</view><input v-model="form.name" /><view
          class="label"
          >联系方式</view
        ><input v-model="form.phone" /><view class="label">服务区域</view
        ><input v-model="form.area" placeholder="例如：滨江区" /><view
          class="label"
          >救助技能</view
        ><textarea
          v-model="form.skills"
          placeholder="填写救助经验、技能、可提供的帮助"
        /><view v-if="user.role === 'VOLUNTEER'" class="row label"
          ><text>当前可接单</text
          ><switch
            :checked="!!form.available"
            color="#287b60"
            @change="form.available = $event.detail.value" /></view
        ><button class="primary" :disabled="busy" @click="save">
          保存资料
        </button></view
      ><view class="card" v-if="user.role === 'CITIZEN'"
        ><view class="order-title">加入志愿者队伍</view
        ><view class="subtitle"
          >申请状态：{{ applications[user.applicationStatus] }}</view
        ><view class="hint">{{ user.applicationNote }}</view
        ><button
          :disabled="busy || user.applicationStatus === 'PENDING'"
          @click="apply"
        >
          提交志愿者申请</button
        ><view class="hint"
          >请先填写上方的联系方式、服务区域和救助技能。</view
        ></view
      ><button @click="logout">退出登录</button></template
    ></view
  >
</template>
<script>
import { request, token, ensureLogin, saveUser } from "../../api";
export default {
  data() {
    return {
      user: null,
      form: {},
      busy: false,
      applications: {
        NONE: "未申请",
        PENDING: "待审核",
        APPROVED: "已通过",
        REJECTED: "已驳回",
      },
    };
  },
  onShow() {
    this.load();
  },
  methods: {
    login: ensureLogin,
    async load() {
      if (!token()) {
        this.user = null;
        return;
      }
      try {
        this.user = await request("/me");
        saveUser(this.user);
        this.form = { ...this.user };
      } catch {}
    },
    async save() {
      this.busy = true;
      try {
        this.user = await request("/me", "PUT", this.form);
        saveUser(this.user);
        uni.showToast({ title: "已保存" });
      } catch {
      } finally {
        this.busy = false;
      }
    },
    async apply() {
      this.busy = true;
      try {
        this.user = await request("/me/apply", "POST", this.form);
        saveUser(this.user);
        uni.showToast({ title: "申请已提交" });
      } catch {
      } finally {
        this.busy = false;
      }
    },
    async logout() {
      try {
        await request("/auth/logout", "POST");
      } catch {}
      uni.removeStorageSync("rescue_token");
      uni.removeStorageSync("rescue_user");
      uni.removeTabBarBadge({ index: 2 });
      this.user = null;
      uni.switchTab({ url: "/pages/home/index" });
    },
  },
};
</script>
