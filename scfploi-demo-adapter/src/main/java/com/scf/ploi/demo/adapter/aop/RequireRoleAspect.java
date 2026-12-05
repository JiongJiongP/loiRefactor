package com.scf.ploi.demo.adapter.aop;

import com.scf.ploi.demo.api.dto.OperatorHeader;
import com.scf.ploi.demo.api.role.RequireRole;
import com.scf.ploi.demo.api.role.Role;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 角色 AOP：@RequireRole 用例方法的统一拦截（切面类放 adapter，生产可下沉 scfp-common 切面/拦截器）。
 * 请求头 X-ROLE 不在注解允许列表 → 403；回调接口与定时任务不加注解，视为系统角色。
 */
@Aspect
@Component
public class RequireRoleAspect {

    @Around("@annotation(requireRole)")
    public Object checkRole(ProceedingJoinPoint pjp, RequireRole requireRole) throws Throwable {
        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            // 安全校验 fail-closed：拿不到请求上下文一律拒绝，不得放行
            throw new ForbiddenException("无请求上下文，拒绝执行");
        }
        HttpServletRequest request = attrs.getRequest();
        String role = request.getHeader(OperatorHeader.X_ROLE);
        Set<String> allowed = Arrays.stream(requireRole.value())
                .map(Enum::name).collect(Collectors.toSet());
        if (role == null || !allowed.contains(role)) {
            throw new ForbiddenException("无权限执行该操作，所需角色：" + allowed);
        }
        return pjp.proceed();
    }
}
