# 用户权限系统（RBAC）

课程《软件设计与体系结构》（2026）大作业 JavaEE 完整工程代码仓库（本仓库仅包含代码与静态资源，不含 Word 实验报告）。

## 目录结构
```text
dingdongji/
└── 大作业_用户权限系统/    # Java 8 + 内嵌 Tomcat 9 + SQLite（兼容 MySQL 8）+ 原生前端 SPA
```

> **安全说明**：公开仓库中的 `大作业_用户权限系统/config/app.properties` 已将 `deepseek.apiKey` 置空。拉取后在网页右上角「作者与 DeepSeek 配置」重新填入即可立即生效（注意关闭可能触发 EdgeOne HTTP 567 的代理/TUN 模式；无 Key 亦可自动降级本地知识库）。

## macOS 快速启动（Apple Silicon / Intel 均原生支持）
```bash
git clone https://github.com/wszxecust/dingdongji.git
cd dingdongji/大作业_用户权限系统
chmod +x start.sh build.sh "启动系统(Mac).command"
./start.sh
```
也可在访达双击 `启动系统(Mac).command`；默认访问 `http://localhost:8088/`。

## Windows 快速启动
双击 `大作业_用户权限系统/start.bat` 即可启动（需本机 Java 8+）。

## 默认演示账号（密码均为 `123456`）
- 超级管理员：`admin`
- 权限管理员：`permadmin`
- 普通用户：`zhangsan`

详细说明与 3 分钟演示流程见 `大作业_用户权限系统/README.md`。
