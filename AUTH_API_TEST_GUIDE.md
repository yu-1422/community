# 社区管理系统 - 认证API测试指南

本指南将帮助您快速测试社区管理系统的登录、注册和获取用户信息API。

## 一、API概述

系统提供了以下三个核心认证API：

1. **用户注册**：`POST /api/auth/register`
2. **用户登录**：`POST /api/auth/login` 
3. **获取当前用户信息**：`GET /api/auth/me`

## 二、快速开始

### 1. 导入Postman测试集合

1. 打开Postman应用
2. 点击"Import"按钮
3. 选择文件：`CommunitySystem-AuthAPI.postman_collection.json`
4. 导入成功后，您将在Collections面板中看到"社区管理系统-认证API"

### 2. 配置环境变量

1. 点击Postman右上角的环境选择器
2. 选择"社区管理系统-开发环境"（如果之前已导入）
3. 如果未导入环境文件，请导入`CommunitySystem-Environment.postman_environment.json`
4. 确保`base_url`的值为`http://localhost:8080/api`

### 3. 启动后端服务

确保您的Spring Boot应用程序正在运行。如果尚未启动，请运行：

```bash
# 在项目根目录执行
mvn spring-boot:run
```

## 三、API详细测试说明

### 1. 用户注册

**请求**：
- 方法：`POST`
- URL：`{{base_url}}/auth/register`
- 内容类型：`application/json`
- 请求体：
  ```json
  {
      "username": "testuser",
      "password": "123456",
      "nickname": "测试用户",
      "phone": "13800138000",
      "email": "test@example.com"
  }
  ```

**成功响应**：
```json
{
  "code": 200,
  "message": "操作成功",
  "data": {
    "token": "[JWT令牌]",
    "user": {
      "id": 1,
      "username": "testuser",
      "nickname": "测试用户",
      "phone": "13800138000",
      "email": "test@example.com",
      // ...其他用户信息
    }
  }
}
```

### 2. 用户登录

**请求**：
- 方法：`POST`
- URL：`{{base_url}}/auth/login`
- 内容类型：`application/json`
- 请求体：
  ```json
  {
      "username": "testuser",
      "password": "123456"
  }
  ```

**成功响应**：
```json
{
  "code": 200,
  "message": "操作成功",
  "data": {
    "token": "[JWT令牌]",
    "user": {
      "id": 1,
      "username": "testuser",
      "nickname": "测试用户",
      // ...其他用户信息
    }
  }
}
```

### 3. 获取当前用户信息

**请求**：
- 方法：`GET`
- URL：`{{base_url}}/auth/me`
- 请求头：`Authorization: Bearer [JWT令牌]`

**成功响应**：
```json
{
  "code": 200,
  "message": "操作成功",
  "data": {
    "id": 1,
    "username": "testuser",
    "nickname": "测试用户",
    // ...其他用户信息
  }
}
```

## 四、使用技巧

### 1. 自动保存JWT令牌

在登录请求的"Tests"标签页中，可以添加以下脚本自动保存JWT令牌到环境变量：

```javascript
if (pm.response.code === 200) {
    const response = pm.response.json();
    if (response.data && response.data.token) {
        pm.environment.set("jwt_token", response.data.token);
        console.log("JWT令牌已保存到环境变量");
    }
}
```

### 2. 常见错误排查

- **401 未授权**：检查JWT令牌是否正确或已过期
- **400 用户名已存在**：尝试使用其他用户名注册
- **400 用户名或密码错误**：检查登录凭证是否正确

## 五、注意事项

1. 请确保在测试完成后，不要在生产环境中使用默认的测试用户
2. 密码使用Spring Security的BCrypt进行加密存储
3. JWT令牌具有一定的有效期，请及时刷新

祝您测试愉快！