# 爪伴 PawDay 前端

在仓库根目录启动 Spring Boot 后，打开新终端运行以下命令。已在 Node.js 24 和 JDK 17 上验证。

```sh
cd frontend
npm ci
npm run dev
```

默认访问 [接口版](http://localhost:5173/)。Vite 将 `/api` 转发到 `http://localhost:8080`，保留路径前缀。可在 `.env.local` 覆盖 `API_TARGET`。数据库密码只应配置在后端，不能放入前端环境变量。

- [本地演示](http://localhost:5173/?mode=mock) 使用当前浏览器存储，与数据库独立。
- `npm test` 运行接口契约和逻辑测试。
- `npm run build` 生成 `dist/`，部署时需将同源 `/api` 代理到后端，或在构建前配置 `VITE_API_BASE`（包含 `/api`）。
- `npm run offline` 生成 `PawDay.html`，双击后进入演示模式。
- 完成上述两种构建后，`npm run test:browser` 用本机 Chrome 测试演示页面和模拟接口响应，可设 `PAWDAY_BROWSER=msedge` 使用 Edge。

## 联调说明

服务类型和业务编号由接口返回。取消审核的管理员入口发送 JSON，普通审核入口使用查询参数。看板从订单创建日期补充趋势，缺少分数或响应时长时不自行估算。

宠物档案依赖 `GET /api/pet/list` 和 `POST /api/pet`。如列表不可用，仍可查看已有订单。交接差异需服务端先支持暂停和宠主确认，不能当作核验一致提交。服务照片上传接口未配置时，页面只在本机预览并按现有接口提交照片数量。可选接口均默认关闭，接入前请核对 `.env.example` 中的请求格式。
