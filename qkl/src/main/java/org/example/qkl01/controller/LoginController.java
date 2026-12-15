package org.example.qkl01.controller;

import lombok.extern.slf4j.Slf4j;
import org.example.qkl01.common.Result;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.DigestUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.PostConstruct;
import javax.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 登录接口。
 * <p>
 * 区块链项目没有引入数据库，账号通过 system.login.accounts 配置，
 * 格式为 account:pwd[:name]，多个账号用英文逗号分隔；
 * pwd 支持明文或 32 位 MD5。
 */
@RestController
@Slf4j
public class LoginController {

    @Value("${system.login.accounts:admin1:123456:管理员1,admin2:123456:管理员2}")
    private String accountsConfig;

    private final Map<String, Account> accounts = new ConcurrentHashMap<>();

    @PostConstruct
    public void init() {
        int id = 1;
        for (String item : accountsConfig.split(",")) {
            String[] parts = item.trim().split(":");
            if (parts.length < 2 || parts[0].trim().isEmpty()) {
                continue;
            }
            Account account = new Account();
            account.id = id++;
            account.account = parts[0].trim();
            account.pwd = parts[1].trim();
            account.name = parts.length > 2 ? parts[2].trim() : account.account;
            accounts.put(account.account, account);
            log.info("[登录] 已加载账号: {} ({})", account.account, account.name);
        }
    }

    @PostMapping("/login/in")
    public Result loginIn(@RequestBody Map<String, Object> body, HttpSession session) {
        String account = body == null ? null : String.valueOf(body.get("account"));
        String pwd = body == null ? null : String.valueOf(body.get("pwd"));

        if (account == null || account.isEmpty() || "null".equals(account)
                || pwd == null || pwd.isEmpty() || "null".equals(pwd)) {
            return Result.fail("请输入账号和密码");
        }

        Account target = accounts.get(account);
        if (target == null || !passwordMatches(pwd, target.pwd)) {
            log.warn("[登录] 账号或密码错误: {}", account);
            return Result.fail("登入失败,请检查账号或密码");
        }

        target.online = true;
        target.token = UUID.randomUUID().toString().replace("-", "");
        session.setAttribute("user", target.account);
        log.info("[登录] 登录成功: {}", account);
        return Result.success("登入成功", toView(target));
    }

    @GetMapping("/login/out")
    public Result loginOut(HttpSession session) {
        Object account = session.getAttribute("user");
        if (account != null) {
            Account target = accounts.get(String.valueOf(account));
            if (target != null) {
                target.online = false;
                target.token = null;
            }
        }
        session.removeAttribute("user");
        return Result.success("退出成功");
    }

    /**
     * 明文直接比对，或把输入做 MD5 后与配置的 MD5 比对。
     */
    private boolean passwordMatches(String input, String stored) {
        if (stored == null) {
            return false;
        }
        if (stored.equals(input)) {
            return true;
        }
        String md5 = DigestUtils.md5DigestAsHex(input.getBytes(StandardCharsets.UTF_8));
        return stored.equalsIgnoreCase(md5);
    }

    private Map<String, Object> toView(Account account) {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("id", account.id);
        view.put("account", account.account);
        view.put("name", account.name);
        view.put("phone", account.phone);
        view.put("email", account.email);
        view.put("online", account.online);
        view.put("token", account.token);
        return view;
    }

    private static class Account {
        private int id;
        private String account;
        private String pwd;
        private String name;
        private String phone;
        private String email;
        private boolean online;
        private String token;
    }
}
