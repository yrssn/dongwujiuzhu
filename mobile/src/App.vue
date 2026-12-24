<script>
import { request, token } from './api';
let noticeTimer;
async function refreshBadge() {
  if (!token()) return;
  try {
    const messages = await request('/messages');
    const count = messages.filter(message => !message.isRead).length;
    if (count) uni.setTabBarBadge({ index: 2, text: count > 99 ? '99+' : String(count), fail() {} });
    else uni.removeTabBarBadge({ index: 2, fail() {} });
  } catch {}
}
export default {
  onShow() { clearInterval(noticeTimer); refreshBadge(); noticeTimer = setInterval(refreshBadge, 10000); },
  onHide() { clearInterval(noticeTimer); }
};
</script>
<style>
page {
  background: #f5f7f2;
  color: #294537;
  font-family: "Microsoft YaHei", sans-serif;
  font-size: 28rpx;
}
view,
text,
input,
textarea,
button {
  box-sizing: border-box;
}
.page {
  padding: 32rpx 30rpx 55rpx;
  max-width: 760px;
  margin: 0 auto;
}
.brand {
  font-weight: bold;
  font-size: 36rpx;
  letter-spacing: 3rpx;
}
.eyebrow {
  color: #7f9a87;
  font-size: 20rpx;
  letter-spacing: 3rpx;
}
.title {
  font-weight: bold;
  font-size: 44rpx;
  line-height: 1.5;
  margin: 15rpx 0;
}
.subtitle {
  color: #899a8b;
  font-size: 25rpx;
  line-height: 1.8;
}
.card {
  background: white;
  border: 1px solid #e8ede5;
  padding: 30rpx;
  border-radius: 24rpx;
  margin: 24rpx 0;
}
.row {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 16rpx;
}
.section-title {
  font-size: 32rpx;
  font-weight: bold;
  margin: 35rpx 0 20rpx;
}
.badge {
  font-size: 22rpx;
  background: #eaf3ed;
  color: #32785d;
  padding: 8rpx 16rpx;
  border-radius: 10rpx;
}
.muted {
  color: #92a091;
  font-size: 23rpx;
}
.label {
  font-size: 25rpx;
  margin: 24rpx 0 12rpx;
  color: #526c5a;
}
input,
textarea,
.picker {
  background: #f5f7f3;
  border: 1px solid #e7ece4;
  border-radius: 12rpx;
  padding: 20rpx;
  width: 100%;
  font-size: 28rpx;
}
input {
  height: 85rpx;
}
textarea {
  height: 180rpx;
}
button {
  font-size: 28rpx;
  border-radius: 14rpx;
  margin: 18rpx 0;
  background: #eef3eb;
  color: #3b6d50;
}
button::after {
  border: 0;
}
button.primary {
  background: #287b60;
  color: white;
}
button.danger {
  color: #b76747;
  background: #fff1e9;
}
.empty {
  text-align: center;
  padding: 80rpx 20rpx;
  color: #98a391;
  font-size: 27rpx;
}
.order-title {
  font-size: 30rpx;
  font-weight: bold;
}
.order-address {
  font-size: 26rpx;
  color: #6f8471;
  margin: 20rpx 0;
  line-height: 1.7;
}
.link {
  color: #2c8064;
  font-size: 25rpx;
}
.photo {
  width: 180rpx;
  height: 160rpx;
  border-radius: 14rpx;
  margin: 12rpx 15rpx 12rpx 0;
}
.hint {
  font-size: 22rpx;
  color: #9b9e84;
  line-height: 1.8;
  margin: 12rpx 0;
}
.divider {
  height: 1px;
  background: #edf0e9;
  margin: 24rpx 0;
}
</style>
