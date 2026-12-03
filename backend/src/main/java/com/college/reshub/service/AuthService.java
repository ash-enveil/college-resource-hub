package com.college.reshub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.college.reshub.common.BizException;
import com.college.reshub.entity.SysUser;
import com.college.reshub.mapper.SysUserMapper;
import com.college.reshub.security.JwtUtil;
import com.college.reshub.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final SysUserMapper userMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    public LoginResult login(String username, String password) {
        SysUser user = userMapper.selectOne(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, username));
        if (user == null || !passwordEncoder.matches(password, user.getPasswordHash())) {
            throw new BizException(401, "用户名或密码错误");
        }
        if (!"ACTIVE".equalsIgnoreCase(user.getStatus())) {
            throw new BizException(403, "账号已被停用");
        }
        LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(), user.getRealName(),
                user.getRole(), user.getSpecialtyId());
        return new LoginResult(jwtUtil.create(loginUser), user.getId(), user.getUsername(),
                user.getRealName(), user.getRole(), user.getSpecialtyId());
    }

    public LoginUser profile(Long userId) {
        SysUser user = userMapper.selectById(userId);
        if (user == null) {
            throw BizException.notFound("用户不存在");
        }
        return new LoginUser(user.getId(), user.getUsername(), user.getRealName(), user.getRole(), user.getSpecialtyId());
    }

    public record LoginResult(String token, Long id, String username, String realName, String role, Long specialtyId) {
    }
}
