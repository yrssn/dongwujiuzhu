<template>
  <section v-loading="loading" class="settings">
    <div class="section-heading">
      <div>
        <h3>系统配置</h3>
        <p>统一管理 AI 图像识别与地图服务，保存后下次调用立即生效</p>
      </div>
      <el-button @click="load" :disabled="saving">重新加载</el-button>
    </div>
    <el-alert
      title="密钥留空表示保留原值；勾选清除后保存才会删除。测试和预览使用已保存的配置。"
      type="info"
      :closable="false"
      show-icon
    />
    <el-form :model="form" label-width="145px" @submit.native.prevent="save">
      <el-card class="settings-card"
        ><div slot="header">AI 图像识别</div>
        <el-form-item label="启用 AI 识别"
          ><el-switch v-model="form.aiEnabled"
        /></el-form-item>
        <el-form-item label="服务类型"
          ><el-select v-model="form.aiProvider"
            ><el-option label="自定义识别适配接口" value="ADAPTER" /><el-option
              label="OpenAI 兼容视觉接口"
              value="OPENAI_COMPATIBLE" /></el-select
        ></el-form-item>
        <el-form-item label="完整接口地址"
          ><el-input
            v-model.trim="form.aiUrl"
            maxlength="1000"
            placeholder="https://服务域名/v1/chat/completions"
          />
          <p class="field-help">
            填写完整 POST 接口地址，不要仅填写域名。远程服务使用
            HTTPS，本机适配接口可使用 HTTP。
          </p></el-form-item
        >
        <el-form-item
          v-if="form.aiProvider === 'OPENAI_COMPATIBLE'"
          label="视觉模型名称"
          ><el-input
            v-model.trim="form.aiModel"
            maxlength="100"
            placeholder="填写服务商提供、支持图片输入的模型名称"
        /></el-form-item>
        <el-form-item label="API 密钥"
          ><el-input
            v-model="form.aiKey"
            show-password
            autocomplete="new-password"
            :disabled="form.clearAiKey"
            :placeholder="
              form.aiKeyConfigured
                ? '已保存 ********；留空保留，输入可替换'
                : '尚未配置，请输入服务密钥'
            "
          /><el-checkbox
            v-model="form.clearAiKey"
            @change="
              (v) => {
                if (v) form.aiKey = '';
              }
            "
            >清除已保存密钥</el-checkbox
          >
          <p class="field-help">
            服务端密钥加密保存，只用于后端调用，不会返回给市民端或志愿者端。
          </p></el-form-item
        >
        <el-form-item label="响应超时"
          ><el-input-number v-model="form.aiTimeout" :min="3" :max="60" />
          秒</el-form-item
        >
        <el-form-item label="协议说明"
          ><p class="field-help" v-if="form.aiProvider === 'ADAPTER'">
            发送 JSON：image 为图片 Base64；返回 JSON：animals
            动物明细数组（animal、quantity），也兼容单个 animal
            为动物种类。配置密钥后使用 Bearer 鉴权。
          </p>
          <p class="field-help" v-else>
            使用 Chat Completions
            图片输入格式。请确认接口与模型支持图片识别，并有可用额度。
          </p></el-form-item
        >
        <el-divider content-position="left"
          >用图片测试已保存的 AI 配置</el-divider
        >
        <el-form-item label="测试图片"
          ><input
            ref="testFile"
            type="file"
            accept="image/png,image/jpeg"
            @change="selectFile" />
          <p class="field-help">
            JPEG / PNG，最大 5MB。点击测试将上传并发送给已配置的 AI
            服务，可能产生服务商调用费用。
          </p>
          <el-button
            :loading="testing"
            :disabled="!file || saving"
            @click="testAi"
            >上传图片并测试识别</el-button
          ><el-alert
            v-if="testResult"
            :title="testResult"
            :type="testOk ? 'success' : 'warning'"
            :closable="false"
            class="test-result"
        /></el-form-item>
      </el-card>
      <el-card class="settings-card"
        ><div slot="header">地图与定位</div>
        <el-form-item label="启用地图"
          ><el-switch v-model="form.mapEnabled"
        /></el-form-item>
        <el-form-item label="地图服务商"
          ><el-tag>腾讯位置服务</el-tag></el-form-item
        >
        <el-form-item label="地图组件 Key"
          ><el-input
            v-model.trim="form.mapKey"
            show-password
            :disabled="form.clearMapKey"
            autocomplete="new-password"
            :placeholder="
              form.mapKeyConfigured
                ? '已保存 ********；留空保留，输入可替换'
                : '请输入腾讯地图 Key'
            "
          /><el-checkbox
            v-model="form.clearMapKey"
            @change="
              (v) => {
                if (v) form.mapKey = '';
              }
            "
            >清除已保存地图 Key</el-checkbox
          >
          <p class="field-help">
            此 Key
            用于浏览器地图组件，会按需下发到登录后的客户端。请在腾讯控制台配置域名白名单、组件权限及额度，不要填写服务端私密签名密钥。
          </p></el-form-item
        >
        <el-form-item label="调用应用名称"
          ><el-input
            v-model.trim="form.mapReferer"
            maxlength="80"
            placeholder="PawRescue"
        /></el-form-item>
        <el-form-item label="生效范围"
          ><p class="field-help">
            H5 地图选点、当前位置选点和位置展示均读取系统配置，无需修改 manifest
            或重新打包。微信小程序使用微信原生地图，仍需在微信平台开通位置权限；App
            原生 SDK 的打包资质不能由网页配置替代。
          </p></el-form-item
        >
        <el-form-item label="地图预览"
          ><el-button :disabled="saving" @click="previewMap"
            >打开已保存地图配置预览</el-button
          >
          <p class="field-help">
            预览可检查 Key
            的实际授权与加载情况，不代表保存配置时已经通过腾讯服务验证。
          </p></el-form-item
        >
      </el-card>
      <div class="settings-save">
        <span class="muted">{{
          form.updatedAt
            ? "上次保存：" + form.updatedAt.replace("T", " ").slice(0, 19)
            : "尚未保存配置"
        }}</span
        ><el-button
          type="primary"
          native-type="submit"
          :loading="saving"
          :disabled="loading"
          >保存全部配置</el-button
        >
      </div>
    </el-form>
    <el-dialog
      title="腾讯地图 · 已保存配置预览"
      :visible.sync="mapVisible"
      width="80%"
      @closed="mapUrl = ''"
      append-to-body
      ><iframe
        v-if="mapVisible && mapUrl"
        :src="mapUrl"
        title="地图配置预览"
        class="map-preview"
        allow="geolocation"
        referrerpolicy="strict-origin-when-cross-origin"
    /></el-dialog>
  </section>
</template>
<script>
import api from "./api";
export default {
  data() {
    return {
      form: {
        aiProvider: "ADAPTER",
        aiEnabled: false,
        mapEnabled: false,
        aiUrl: "",
        aiKey: "",
        aiModel: "",
        aiTimeout: 15,
        mapKey: "",
        mapReferer: "PawRescue",
        clearAiKey: false,
        clearMapKey: false,
      },
      loading: true,
      saving: false,
      testing: false,
      file: null,
      testResult: "",
      testOk: false,
      mapVisible: false,
      mapUrl: "",
    };
  },
  mounted() {
    this.load();
  },
  methods: {
    assign(data) {
      this.form = {
        ...data,
        aiKey: "",
        mapKey: "",
        clearAiKey: false,
        clearMapKey: false,
      };
    },
    async load() {
      this.loading = true;
      try {
        this.assign(await api.get("/admin/settings"));
        this.testResult = "";
      } catch {
      } finally {
        this.loading = false;
      }
    },
    async save() {
      this.saving = true;
      try {
        this.assign(await api.put("/admin/settings", this.form));
        this.testResult = "";
        this.$message.success("配置已保存，下次调用立即生效");
      } catch {
      } finally {
        this.saving = false;
      }
    },
    selectFile(e) {
      const file = e.target.files[0];
      this.testResult = "";
      if (
        file &&
        (!["image/jpeg", "image/png"].includes(file.type) ||
          file.size > 5 * 1024 * 1024)
      ) {
        this.file = null;
        e.target.value = "";
        this.$message.error("请选择5MB以内的JPEG或PNG图片");
        return;
      }
      this.file = file;
    },
    async testAi() {
      this.testing = true;
      this.testResult = "";
      try {
        let body = new FormData();
        body.append("file", this.file);
        let upload = await api.post("/uploads", body);
        let result = await api.post(
          "/admin/settings/test-ai",
          { url: upload.url },
          { timeout: 70000 },
        );
        this.testOk = !!result.available;
        this.testResult = result.available
          ? "识别成功：" +
            (result.animals || [{ animal: result.animal, quantity: 1 }])
              .map((x) => x.animal + " " + x.quantity + " 只")
              .join("、")
          : result.message;
      } catch {
        this.testOk = false;
        this.testResult = "测试失败，请检查网络和已保存配置";
      } finally {
        this.testing = false;
      }
    },
    async previewMap() {
      try {
        let c = await api.get("/config/client");
        if (!c.mapEnabled || !c.mapKey) {
          this.$message.warning("请先启用地图、配置Key并保存");
          return;
        }
        this.mapUrl =
          "https://apis.map.qq.com/tools/locpicker?search=1&type=1&key=" +
          encodeURIComponent(c.mapKey) +
          "&referer=" +
          encodeURIComponent(c.mapReferer);
        this.mapVisible = true;
      } catch {}
    },
  },
};
</script>
<style scoped>
.settings {
  max-width: 1100px;
}
.settings-card {
  margin-top: 22px;
}
.settings .el-form-item {
  margin-bottom: 22px;
}
.field-help {
  font-size: 12px;
  color: #819084;
  line-height: 1.8;
  margin: 8px 0 0;
}
.settings-save {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin: 24px 0;
}
.map-preview {
  width: 100%;
  height: 65vh;
  border: 0;
}
.test-result {
  margin-top: 14px;
}
.settings .el-input,
.settings .el-select {
  max-width: 640px;
}
</style>
