package cn.rescue.model;

import com.baomidou.mybatisplus.annotation.*;

@TableName("notice")
public class Notice {
  @TableId(type = IdType.AUTO)
  public Long id;

  public Long userId;
  public Long orderId;
  public String title;
  public String content;
  public Integer isRead;
  public String createdAt;
}
