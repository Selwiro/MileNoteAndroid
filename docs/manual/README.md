# 用户手册

Android 1.1.0 中文用户手册的源文件。内容覆盖安装、建车、记账、能耗、保养、报告、导入导出、备份、WebDAV、OCR、数据体检和设置。

## 本地预览

在本目录执行：

```bash
python3 -m venv .venv
.venv/bin/pip install -r requirements.txt
.venv/bin/mkdocs serve
```

打开终端给出的本地地址。改 `docs/` 下的 Markdown 后页面会自动刷新。

## 生成静态页面

```bash
.venv/bin/mkdocs build
```

输出在 `site/`，不要提交。正式发布时把 `site/` 的内容放到 `gh-pages` 分支的 `manual/`。
发布前先跑 `mkdocs build --strict`，链接或导航有遗漏会直接失败。

## 写作约定

- 以 Android 当前正式版的行为为准；不把未发布功能写进线上手册。
- 按界面顺序写：在哪里、填什么、点完会出现什么。字段含义、计算口径和失败处理紧跟操作。
- 界面路径统一写成「我的 → 备份与还原」；按钮和字段名用「」标出。
- 图能不用就不放。确实需要时只用合成演示数据，必须写替代文字。
- 新增或改动功能时，同步检查对应章节；不要只改 README。
