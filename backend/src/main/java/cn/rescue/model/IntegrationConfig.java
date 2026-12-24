package cn.rescue.model;

import com.baomidou.mybatisplus.annotation.*;

@TableName("integration_config")
public class IntegrationConfig {
  @TableId(type = IdType.INPUT)
  public Long id;

  public String configJson;
  public Integer version;
  public String updatedAt;
  public Long updatedBy;
}
