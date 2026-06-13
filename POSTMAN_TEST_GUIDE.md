# Postman测试指南

本指南将帮助您使用Postman测试社区管理系统的后端API接口。

## 一、Postman环境准备

### 1. 安装Postman

前往[Postman官网](https://www.postman.com/downloads/)下载并安装适合您操作系统的最新版本。

### 2. 设置环境变量

为了方便测试不同环境（开发、测试、生产）的API，可以设置Postman环境变量：

1. 在Postman中点击左侧面板的"Environments"图标
2. 点击"+"号创建新环境，命名为"社区管理系统-开发环境"
3. 添加以下环境变量：
   
   | 变量名 | 当前值 | 描述 |
   |-------|-------|------|
   | base_url | http://localhost:8080/api | API基础URL |
   | user_id | 1 | 测试用用户ID |

4. 点击"Save"保存环境

## 二、API文档访问

该项目集成了SpringDoc OpenAPI（Swagger），可以直接通过浏览器访问API文档：

1. 确保应用程序已经启动
2. 打开浏览器，访问 `http://localhost:8080/swagger-ui/index.html`
3. 在Swagger界面中可以查看所有API接口的详细信息，并直接在页面上进行测试

## 三、Postman集合导入

### 方法一：手动创建集合

1. 点击Postman左侧面板的"Collections"图标
2. 点击"+ New Collection"，命名为"社区管理系统API"
3. 在集合下创建文件夹，如"收藏管理"、"用户管理"等
4. 根据Swagger文档手动添加API请求

### 方法二：通过OpenAPI导入

1. 确保应用程序已经启动
2. 在Postman中点击"Import"按钮
3. 选择"Link"选项卡
4. 输入 `http://localhost:8080/v3/api-docs`
5. 点击"Continue"，然后按照提示完成导入

## 四、CollectionController测试用例

下面是对`CollectionController`中各API接口的详细测试用例：

### 1. 获取用户的收藏列表

**请求信息**
- 方法：GET
- URL：`{{base_url}}/collection/list?userId={{user_id}}&pageNum=1&pageSize=10`
- 请求参数：
  - userId：用户ID（必需）
  - pageNum：页码，默认1
  - pageSize：每页数量，默认10
  - type：收藏类型（可选）
- 认证：无（如果启用了Spring Security，需要添加认证头）

**测试步骤**
1. 选择"收藏管理"文件夹，点击"+ Add Request"，命名为"获取收藏列表"
2. 选择GET方法，输入URL `{{base_url}}/collection/list?userId={{user_id}}&pageNum=1&pageSize=10`
3. 选择之前创建的环境
4. 点击"Send"发送请求

**预期响应**
```json
{
  "code": 200,
  "message": "操作成功",
  "data": {
    "records": [
      {
        "id": 1,
        "userId": 1,
        "targetId": 1001,
        "targetType": 1,
        "createTime": "2023-10-05T10:30:00",
        "updateTime": null,
        "deleted": null
      }
    ],
    "total": 1,
    "size": 10,
    "current": 1,
    "orders": [],
    "optimizeCountSql": true,
    "searchCount": true,
    "countId": null,
    "maxLimit": null,
    "pages": 1
  }
}
```

### 2. 检查是否已收藏

**请求信息**
- 方法：GET
- URL：`{{base_url}}/collection/is-collected?userId={{user_id}}&itemId=1001&type=1`
- 请求参数：
  - userId：用户ID（必需）
  - itemId：收藏项目ID（必需）
  - type：收藏类型（必需）

**测试步骤**
1. 创建新请求，命名为"检查是否已收藏"
2. 选择GET方法，输入URL `{{base_url}}/collection/is-collected?userId={{user_id}}&itemId=1001&type=1`
3. 点击"Send"发送请求

**预期响应**
```json
{
  "code": 200,
  "message": "操作成功",
  "data": true  // true表示已收藏，false表示未收藏
}
```

### 3. 切换收藏状态（收藏/取消收藏）

**请求信息**
- 方法：POST
- URL：`{{base_url}}/collection/toggle`
- 请求体（Body）：JSON格式
  ```json
  {
    "userId": {{user_id}},
    "itemId": 1001,
    "type": 1
  }
  ```

**测试步骤**
1. 创建新请求，命名为"切换收藏状态"
2. 选择POST方法，输入URL `{{base_url}}/collection/toggle`
3. 在"Body"选项卡中选择"raw"和"JSON"格式
4. 输入上述JSON请求体
5. 点击"Send"发送请求

**预期响应**
```json
{
  "code": 200,
  "message": "操作成功",
  "data": null
}
```

### 4. 删除收藏

**请求信息**
- 方法：DELETE
- URL：`{{base_url}}/collection/1` （1为收藏ID）

**测试步骤**
1. 创建新请求，命名为"删除收藏"
2. 选择DELETE方法，输入URL `{{base_url}}/collection/1`
3. 点击"Send"发送请求

**预期响应**
```json
{
  "code": 200,
  "message": "操作成功",
  "data": null
}
```

### 5. 测试CollectionMapper2注入状态

**请求信息**
- 方法：GET
- URL：`{{base_url}}/collection/test-mapper`

**测试步骤**
1. 创建新请求，命名为"测试Mapper注入"
2. 选择GET方法，输入URL `{{base_url}}/collection/test-mapper`
3. 点击"Send"发送请求

**预期响应**
```json
{
  "code": 200,
  "message": "操作成功",
  "data": "CollectionMapper2注入成功！类型：com.sun.proxy.$ProxyXXX"
}
```

## 五、认证设置（如果启用了Spring Security）

如果应用程序启用了Spring Security认证，需要在Postman中设置认证头：

1. 首先获取JWT令牌（通过登录API）
2. 在Postman中选择请求，点击"Headers"选项卡
3. 添加一个新的Header：
   - Key: Authorization
   - Value: Bearer [获取到的JWT令牌]

## 六、常见问题与解决方案

### 1. 连接超时

**问题**：请求时显示"Could not get any response"或"Connection refused"

**解决方案**：
- 确认应用程序是否已启动
- 检查应用程序运行的端口是否为8080
- 检查防火墙设置，确保端口未被阻止

### 2. 401 Unauthorized

**问题**：返回401状态码，提示"未授权"

**解决方案**：
- 检查是否正确设置了认证头
- 确认JWT令牌是否过期，如过期需要重新获取

### 3. 404 Not Found

**问题**：返回404状态码，提示"资源不存在"

**解决方案**：
- 检查URL是否正确
- 确认请求方法是否正确（GET/POST/PUT/DELETE）
- 检查路径参数是否正确

### 4. 500 Internal Server Error

**问题**：返回500状态码，提示"服务器内部错误"

**解决方案**：
- 检查请求参数是否符合要求
- 查看应用程序日志，定位具体错误原因
- 确认数据库连接是否正常

## 七、高级功能

### 1. 批量测试

Postman支持使用Collection Runner批量执行请求：
1. 选择要运行的集合
2. 点击"Run"按钮
3. 选择环境和迭代次数
4. 点击"Run Collection"开始执行

### 2. 自动化测试脚本

可以在Postman中编写JavaScript测试脚本，验证响应结果：

```javascript
// 验证响应状态码
pm.test("Status code is 200", function() {
    pm.response.to.have.status(200);
});

// 验证返回数据格式
pm.test("Response format is JSON", function() {
    pm.response.to.have.header("Content-Type", "application/json");
});

// 验证响应内容
pm.test("Response contains success data", function() {
    var jsonData = pm.response.json();
    pm.expect(jsonData.code).to.eql(200);
    pm.expect(jsonData.message).to.eql("操作成功");
});
```

## 八、注意事项

1. 测试环境与生产环境分离，避免测试数据污染生产环境
2. 定期更新API集合，保持与最新代码一致
3. 为重要API编写自动化测试脚本，确保功能稳定
4. 在团队协作中共享API集合和环境配置，提高协作效率

祝您测试顺利！