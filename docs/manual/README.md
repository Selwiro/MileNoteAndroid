# 用户手册

Android 1.1.0 用户手册（中文 / English）的源文件。中文在 `docs/`，英文在 `docs/en/`；内容覆盖安装、建车、记账、能耗、保养、报告、导入导出、备份、WebDAV、OCR、数据体检和设置。

## 本地预览

在本目录创建一次虚拟环境并安装依赖：

```bash
python3 -m venv .venv
.venv/bin/pip install -r requirements.txt
```

中文手册：

```bash
.venv/bin/mkdocs serve
```

英文手册：

```bash
.venv/bin/mkdocs serve -f mkdocs.en.yml
```

打开终端给出的本地地址。改 `docs/` 下的 Markdown 后页面会自动刷新。

## 生成静态页面

```bash
.venv/bin/mkdocs build --strict -f mkdocs.yml     # 中文 → site/
.venv/bin/mkdocs build --strict -f mkdocs.en.yml  # 英文 → site-en/
```

两个输出目录都不要提交。正式发布时把 `site/` 的内容放到 `gh-pages` 分支的 `manual/`，把 `site-en/` 的内容放到 `manual/en/`。发布前先跑 `--strict`，链接或导航有遗漏会直接失败。

## 两种语言怎么协作

- 中英各有一份 `mkdocs` 配置：`mkdocs.yml` 用中文导航、`language: zh`、`site_url` 指向 `/manual/`；`mkdocs.en.yml` 用英文导航、`language: en`、`site_url` 指向 `/manual/en/`。页头的语言选择器来自两份配置的 `extra.alternate`。
- 中文构建用 `exclude_docs: en/` 排除英文源文件；英文构建的 `docs_dir` 是 `docs/en/`。
- 英文站只有 Markdown；`docs/en/assets` 和 `docs/en/stylesheets` 是指向 `docs/` 的符号链接，品牌小图和 `extra.css` 只有一份，改样式不用两边改。
- 新增或改动页面、章节或链接时，中文和英文一起改，并保持两边文件名与锚点一致。

## 写作约定

- 以 Android 当前正式版的行为为准；不把未发布功能写进线上手册。
- 按界面顺序写：在哪里、填什么、点完会出现什么。字段含义、计算口径和失败处理紧跟操作。
- 界面路径统一写成「我的 → 备份与还原」；按钮和字段名用「」标出。英文版沿用 App 英文界面的实际文案（`tr()` 的英文参数、`DataLabels` 的显示名），路径写成 “Me → Backup & restore”，按钮名用双引号标出。
- 图能不用就不放。确实需要时只用合成演示数据，必须写替代文字。
- 新增或改动功能时，同步检查对应章节；不要只改 README。中文版有英文版也要有，反之亦然。
