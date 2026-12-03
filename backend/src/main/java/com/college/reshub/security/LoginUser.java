package com.college.reshub.security;

public record LoginUser(Long id, String username, String realName, String role, Long specialtyId) {
}
