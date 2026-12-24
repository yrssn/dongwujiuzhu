package cn.rescue.model;

import com.baomidou.mybatisplus.annotation.*;

@TableName("auth_session")
public class AuthSession {
  @TableId(type = IdType.AUTO)
  public Long id;

  public Long userId;
  public String tokenHash;
  public String expiresAt;
}
