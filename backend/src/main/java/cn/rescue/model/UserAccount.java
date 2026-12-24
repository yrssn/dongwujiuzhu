package cn.rescue.model;

import com.baomidou.mybatisplus.annotation.*;

@TableName("user_account")
public class UserAccount {
  @TableId(type = IdType.AUTO)
  public Long id;

  public String username;
  @com.fasterxml.jackson.annotation.JsonIgnore public String passwordHash;
  public String name;
  public String phone;
  public String role;
  public Integer enabled;
  public String area;
  public String skills;
  public Integer available;
  public String applicationStatus;
  public String applicationNote;
}
