# SQLite 持久化说明

正常启动默认使用sqlite配置，数据文件位于项目工作目录的petclinic.sqlite。Maven和Gradle均已加入SQLite JDBC驱动及与当前Hibernate版本匹配的社区方言。

```powershell
cd "D:\软工课程项目\spring-petclinic"
mvn spring-boot:run "-Dspring-boot.run.arguments=--server.port=8081"
```

- 排班、预约、病历及主人宠物资料写入文件，关闭应用或重启后保留。
- 初始化只创建不存在的表；不执行DROP，不重建旧表。
- 基础资料以bootstrap_marker标记首次导入，不覆盖后来修改，也不在重启时恢复用户删除的数据。
- 演示预约初始化支持SQLite，按日期和编号防重，不覆盖手工记录；可用启动参数 `--clinic.demo.enabled=false` 关闭。
- 数据文件及SQLite WAL/SHM辅助文件已加入Git忽略规则。备份时先正常停止应用，再复制数据库及仍存在的辅助文件。
- 使用单连接池、SQLite外键校验、WAL和10秒忙等待。SQLite不提供与MySQL相同的行锁语义；本配置适合本课程的单应用实例，不支持多个应用进程共用该文件提供并发服务。
- 原H2内存中的临时数据不会自动迁移。原MySQL/PostgreSQL配置仍可显式选择。
- 测试默认使用隔离H2；SqlitePersistenceTests使用临时文件，两次启动应用验证完整接诊、正式病历、主人资料修改、外键及基础资料防重复，绝不使用正式petclinic.sqlite。

不要从不同工作目录启动同一相对路径配置，否则会生成不同数据库文件。需要固定位置时设置 `spring.datasource.url`，并保留原连接参数。

后续增加或修改表结构需要独立迁移脚本；CREATE TABLE IF NOT EXISTS不会自动修改已有列。
