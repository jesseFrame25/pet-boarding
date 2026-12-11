# 宠伴寄养 · 宠物寄养门店管理系统 V1

单门店、本机浏览器操作、线下收退款。基于 RuoYi-Vue、Spring Boot、Vue 3、Element Plus、MySQL 和 Redis。工程使用独立的数据目录与端口。

## 本机启动（macOS）

1. 在本目录执行 `./scripts/local-services.sh`。使用机器已有的 MySQL 和 Redis 可执行文件，启动本项目的 MySQL（3312）和 Redis（6382），并在 `.local` 初始化数据库及本机配置。脚本重复执行保留业务数据。
2. 在 IDEA 打开 `backend/pom.xml`，使用本机 JDK 21 导入 Maven。选 **Pet Boarding** 运行配置启动，后端监听 `127.0.0.1:8082`。若手动运行 `com.ruoyi.RuoYiApplication`，工作目录选 `backend`，程序参数设为 `--spring.config.additional-location=file:../.local/application-workstation.yml`。
3. 在 VS Code 打开 `frontend`。首次在新环境安装依赖时执行 `npm ci`，随后执行 `npm run dev`。
4. 打开 [本地后台](http://127.0.0.1:5176)，使用仅供本机初始化的 `admin` / `admin123` 登录。管理员从 **系统管理 → 用户管理** 添加店员，角色选「寄养前台」或「照护与美容」。首次开始真实门店录入前，修改演示管理员密码。

新目录初始化使用项目独立的 MySQL 账号与随机令牌密钥。前后端及数据服务均监听本机回环地址。开发端口 5176 通过 Vite 代理转发到后端 8082。

如果 MySQL 的可执行文件目录不是 `/usr/local/mysql/bin`，先设置 `PET_MYSQL_BIN` 指向包含 `mysqld`、`mysql` 和 `mysqladmin` 的目录，再运行脚本。

## Windows 或使用已有 MySQL 和 Redis

1. 启动本机 MySQL 8 和 Redis。新建空的 `pet_boarding` 数据库，字符集选择 `utf8mb4`，并准备有权限访问该库的 MySQL 账号。
2. 第一次初始化时，在这个新库中按顺序执行 `backend/sql/ry_20261117.sql`、`backend/sql/quartz.sql` 和 `backend/sql/pet_boarding.sql`。前两个脚本会重建同名表，仅用于空库初始化。
3. 在仓库根目录建 `.local` 文件夹，把 `backend/application-workstation.example.yml` 复制为 `.local/application-workstation.yml`，按本机配置填写 MySQL 账号、密码、端口和 Redis 连接参数，并给 `token.secret` 填入自己的随机字符串。
4. 用 IDEA 打开 `backend/pom.xml`，选择 JDK 21，运行 **Pet Boarding**。用 VS Code 打开 `frontend`，安装 Node.js 后执行 `npm ci` 和 `npm run dev`。浏览器打开 [本地后台](http://127.0.0.1:5176)，使用初始化账号 `admin` / `admin123` 登录。

## 界面品牌

宠伴寄养采用白色与暖橙色界面。小狗标志用于登录页、后台导航及浏览器标签。登录后从左侧「门店业务」直达工作台、会员、寄养、洗护、照护、结算和目录维护。

## 门店操作

- **会员与宠物**办理会员、建立宠物档案、回查历史。主人有会员编号，一只宠物沿用一个档案编号，每笔寄养和洗护分别有业务编号。
- **笼位与寄养**按日期查看空位和待清洁笼位，办理预约、入住、续住、换笼及离店。预约区间按入住日计、离店日止。结算按实际入住到结算当天的天数计算，最低一晚。
- **洗护服务**创建独立洗护单或挂入寄养单，分派、执行和完成。服务单保留下单时的价格。
- **照护与异常**入住时生成当天照护任务，后端每天继续生成在店任务。可分派、补录、上报并更新异常。
- **结算台**登记押金、实收与退款，结清后生成凭据。处理接宠交接后，笼位进入待清洁。**目录维护**提供价格、笼位和服务配置。

## 六人演示顺序

用同一只宠物与同一张寄养单贯穿演示。

1. 启动工程、管理员登录、配置店员角色。
2. 办主人会员、登记宠物、展示唯一编号及历史入口。
3. 查看笼位、创建预约并办理入住。
4. 追加洗澡服务、完成照护并登记一条异常。
5. 核对押金和洗护费用，结清账单并办理离店。
6. 确认笼位清洁，展示门店工作台、宠物历史和关键验收结果。

## 构建

后端在 `backend` 执行 `mvn package`。前端在 `frontend` 执行 `npm run build:prod`。
