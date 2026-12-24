package cn.rescue.model;

import com.baomidou.mybatisplus.annotation.*;

@TableName("order_event")
public class OrderEvent {
  @TableId(type = IdType.AUTO)
  public Long id;

  public Long orderId;
  public Long actorId;
  public String action;
  public String note;
  public String createdAt;
}
