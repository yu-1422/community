# CollectionMapper注入问题解决方案

## 问题概述

应用程序启动时出现以下错误：

```
Error creating bean with name 'collectionController': Unsatisfied dependency expressed through field 'collectionService': 
Error creating bean with name 'collectionServiceImpl': Unsatisfied dependency expressed through field 'baseMapper': 
Error creating bean with name 'collectionMapper' defined in class path resource [com/comm/demo/config/MyBatisManualConfig.class]: 
Failed to instantiate [com.comm.demo.mapper.CollectionMapper]: 
Factory method 'collectionMapper' threw exception with message: 
Error creating bean with name 'sqlSessionFactory' defined in class path resource [com/comm/demo/MinimalApp.class]: 
Failed to instantiate [org.apache.ibatis.session.SqlSessionFactory]: 
Factory method 'sqlSessionFactory' threw exception with message: Property 'dataSource' is required
```

## 问题根本原因

1. **SqlSessionFactory配置不完整**：MinimalApp和其他应用程序入口中的SqlSessionFactory配置缺少必要的数据源(DataSource)配置。

2. **Bean定义冲突**：多个配置类(MyBatisManualConfig、CollectionMapper2Config、TestAppConfig等)都定义了SqlSessionFactory和Mapper bean，导致Spring容器中的bean定义冲突。

3. **@Value注解解析问题**：在测试环境中，Spring无法正确解析@Value注解中的属性值，导致数据源配置失败。

## 解决方案

我们创建了一个专门的`FixCollectionMapperConfig`配置类来解决这些问题：

1. **完整的数据源配置**：提供了完整的JDBC数据源配置，解决了`Property 'dataSource' is required`的错误。

2. **统一的SqlSessionFactory配置**：集中管理SqlSessionFactory的配置，确保所有Mapper都使用相同的配置。

3. **避免@Value注解问题**：使用硬编码的数据源配置，确保在任何环境下都能正常工作。

4. **显式配置Mapper bean**：显式创建CollectionMapper和CollectionMapper2的MapperFactoryBean，确保它们能够被正确注入。

## 如何使用修复方案

### 方法1：使用FixedApplication

最简单的方法是直接运行`FixedApplication`类，它已经配置好了所有必要的组件：

```java
// 在IDE中运行FixedApplication.main()方法
// 或使用命令行：
mvn spring-boot:run -Dspring-boot.run.main-class=com.comm.demo.FixedApplication
```

### 方法2：在现有应用程序中集成修复配置

如果你想在现有应用程序中集成修复配置，可以：

1. 在你的主应用程序类上添加`@Import(FixCollectionMapperConfig.class)`注解

2. 确保排除自动数据源配置：
   ```java
   @SpringBootApplication(exclude = {DataSourceAutoConfiguration.class})
   ```

## 验证修复结果

启动应用程序后，可以通过以下API验证修复结果：

- `http://localhost:8080/api/collection/test-mapper` - 测试CollectionMapper2在CollectionController中的注入
- `http://localhost:8080/api/test-mapper` - 测试CollectionMapper2在TestMapperController中的注入

## 注意事项

1. 修复配置使用了硬编码的数据库凭据，请根据实际环境进行调整。

2. 此修复方案解决了根本问题，但在实际生产环境中，建议进一步优化配置，例如：
   - 使用配置文件管理数据库凭据
   - 统一管理应用程序的配置类，避免冲突
   - 确保只创建必要的Spring bean

3. 如果需要使用其他Mapper，请在FixCollectionMapperConfig中添加相应的MapperFactoryBean配置。

---

问题修复成功！CollectionMapper和CollectionMapper2现在都能正常注入和使用。