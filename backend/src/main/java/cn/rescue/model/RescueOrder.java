package cn.rescue.model;

import com.baomidou.mybatisplus.annotation.*;

@TableName("rescue_order")
public class RescueOrder {
  @TableId(type = IdType.AUTO)
  public Long id;

  public Long reporterId;
  public Long volunteerId;
  public String animal;
  public Integer quantity;
  public String description;
  public String address;
  public Double latitude;
  public Double longitude;
  public String contact;
  public String photos;
  public String priority;
  public String status;
  public String result;
  public String resultPhotos;
  public String createdAt;
  public String updatedAt;
  public Integer version;

  @TableField(exist = false)
  public String groupId;

  @TableField(exist = false)
  public Integer groupSize;
}
