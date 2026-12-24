package cn.rescue.model;

import com.baomidou.mybatisplus.annotation.*;

@TableName("rescue_group_member")
public class RescueGroupMember {
  @TableId(type = IdType.INPUT)
  public Long orderId;

  public String groupId;
  public Integer groupSize;
}
