# 宠物上门喂养与代遛服务预约平台

## 技术栈
- 后端：Spring Boot 4 + MyBatis-Plus 3.5.19 + MySQL 8
- 前端：Vue 3 + Element Plus + ECharts（frontend/）

## 启动后端
1. 安装 JDK 17、MySQL 8
2. 新建数据库 `pet_care`，执行 `sql/schema.sql`
3. 修改 `src/main/resources/application.yml` 中的数据库密码
4. 运行 `PetCareBackendApplication`，端口 8080

## 启动前端
cd frontend
npm install
npm run dev
