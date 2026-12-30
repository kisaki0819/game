# 尖塔幻刃 (SpireBlade)

横屏 2D 像素二次元肉鸽动作手游。

## 自动构建 APK 与无卸载覆盖更新说明

1. **自动构建 APK**：每次推送代码到 `main` / `master` 分支，GitHub Actions (`.github/workflows/build-apk.yml`) 会自动编译 APK，并上传至 **Actions Artifacts** 与 **GitHub Releases** 页面供直接下载安装。
2. **保留数据直接覆盖更新（无需卸载旧版）**：
   - 应用固定包名 `com.aistudio.spireblade.vkrmqx`。
   - 每次构建使用仓库中固定的 `debug.keystore.base64` 解码签名，确保前后版本签名完全一致（同时兼容 Firebase Google 登录）。
   - `versionCode` 会随每次构建自动递增（`1 + GITHUB_RUN_NUMBER`），Android 系统可直接执行覆盖安装。
3. **可选正式发布签名**：如需同时产出 Release 签名包，可在 GitHub 仓库 `Settings -> Secrets and variables -> Actions` 中配置 `KEYSTORE_BASE64`、`STORE_PASSWORD`、`KEY_PASSWORD`。
