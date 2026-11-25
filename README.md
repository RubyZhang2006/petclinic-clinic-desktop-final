# 宠物诊所预约与接诊管理系统

基于 [Spring PetClinic](https://github.com/spring-projects/spring-petclinic) 扩展的课程项目，包含 Spring Boot Web 应用与 Electron Windows 桌面端。此仓库为独立发布仓库，保留原项目 Apache-2.0 许可证及源码版权声明。

## 功能

- OWNER、VET、ADMIN 三角色登录、注册及数据权限隔离。
- 个人与宠物档案、新增/注销宠物、性别与健康状况、头像上传。
- 预约、取消、改约、接诊工作台、病历草稿和正式提交。
- 管理员预约/接诊总览、主人详情展开表、账号管理。
- 08:00–17:00 营业，12:00–13:30 午休；未来一周课表默认开放，确认切换，占用保护。
- SQLite 持久化，中英文切换；Electron 桌面启动与 Windows 安装打包。

## 目录

- `spring-petclinic/`：Web 应用源码、测试及设计文档。
- `desktop/`：Electron 主进程、打包配置与退出逻辑测试。
- [双人分工说明](spring-petclinic/docs/分工说明.md)：按提交记录逐条列出两位成员各自负责的模块、实现细节与验证结果。
- [项目设计文档索引](spring-petclinic/docs/README.md)。

## Web 启动

需要 Java 17 和 Maven。在 `spring-petclinic` 目录执行：

```sh
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081 --spring.profiles.active=sqlite"
```

访问 http://localhost:8081 。数据库首次运行时创建。无既有管理员且未指定初始密码时，管理员一次性凭据写入运行目录的 `local/bootstrap-credentials.txt`，登录后须修改；公开仓库不提供固定管理员密码，也不包含原用户账号。

## 桌面构建

Windows 开发环境需 Node.js（满足所安装 Electron 的 engines 要求）、Java 17、Maven。

1. 在 `spring-petclinic` 执行 `mvn package`。
2. 创建 `desktop/backend`，将生成的可执行 JAR 复制并命名为 `petclinic.jar`。
3. 在 `desktop/runtime` 准备合规可分发的 Windows x64 Java 17 环境，确保 `runtime/bin/java.exe` 存在。运行环境及其许可证由构建者准备，不在此源码仓库中分发。
4. 在 `desktop` 执行 `npm ci`；首次需下载 Electron。`electronDist` 复用本地 `node_modules/electron/dist`，请先确认 Electron 安装完整。
5. `npm start` 启动开发版；`npm test` 验证退出行为；`npm run dist` 生成 NSIS 安装包。

默认首次启动初始化新的 SQLite 数据库。`backend/seed.sqlite` 是可选初始数据，只有目标数据库不存在时才导入；本公开仓库不包含该文件，发布前应只使用经过脱敏的演示数据。

## 测试与限制

Web 最近已有完整回归记录为118项、0失败、2项Docker依赖跳过；桌面退出逻辑2项。它们是开发阶段记录，不代表本次发布重新完整验收，也不代表所有平台或公网环境均通过。

桌面版各机器独立保存数据，不自动同步。生产部署、多实例、高并发及其他数据库的完整迁移验收不在当前交付范围。安装位置应与源码目录分开，详见 `desktop/INSTALLATION.md`。

## 公开内容范围

仅发布源码、锁文件、文档、测试与项目必要图片。不发布实际 SQLite、账号密码文件、备份、构建日志、运行时、node_modules、编译 JAR 或 Windows 安装包。测试中出现的固定口令仅用于隔离测试，不是部署账号。

## 来源与许可

原项目为 Spring Projects 的 Spring PetClinic，原始版权声明保留。本扩展源码以 Apache-2.0 发布，见 [LICENSE](LICENSE)。Electron、Java 和其他依赖保留各自许可证；未将这些二进制运行环境纳入本仓库。
