package com.hazard.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.hazard.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 用户Mapper接口
 * 继承MyBatis-Plus的BaseMapper,自动拥有CRUD方法
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
    
    /**
     * 根据OpenID查询用户
     * 
     * @param openid 微信OpenID
     * @return 用户对象
     */
    @Select("SELECT * FROM t_user WHERE openid = #{openid}")
    User selectByOpenid(@Param("openid") String openid);
    
    /**
     * 查询指定层级的用户列表
     * 
     * @param level 用户层级
     * @return 用户列表
     */
    @Select("SELECT * FROM t_user WHERE level = #{level} AND status = 1")
    List<User> selectByLevel(@Param("level") Integer level);
    
    /**
     * 查询比指定层级高一级的用户列表
     * 用于隐患推送时查找下一级接收人
     * 
     * @param level 当前层级
     * @return 更高一级的用户列表
     */
    @Select("SELECT * FROM t_user WHERE level = #{level} + 1 AND status = 1")
    List<User> selectNextLevelUsers(@Param("level") Integer level);
}
