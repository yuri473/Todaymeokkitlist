package com.todaymeokkit.account;

import com.todaymeokkit.domain.AppUser;
import com.todaymeokkit.domain.TextRules;
import com.todaymeokkit.repository.AppUserRepository;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원가입·로그인 계정 (명세 §3).
 * 아이디: 소문자 ASCII 4–24자, 표시명 2–20자, 비밀번호 10자 이상·UTF-8 72바이트 이하(BCrypt 한계).
 */
@Service
public class AccountService implements UserDetailsService {
    public static final Pattern USERNAME = Pattern.compile("[a-z0-9_]{4,24}");

    private final AppUserRepository users;
    private final PasswordEncoder encoder;

    public AccountService(AppUserRepository users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    /** 필드별 오류 메시지 키. 비어 있으면 유효. */
    public Map<String, String> validate(String username, String displayName, String password, String passwordConfirm) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (username == null || !USERNAME.matcher(username).matches()) {
            errors.put("username", "signup.error.username");
        }
        if (TextRules.clean(displayName, TextRules.NICKNAME_MIN, TextRules.NICKNAME_MAX) == null) {
            errors.put("displayName", "signup.error.displayName");
        }
        if (password == null || password.codePointCount(0, password.length()) < 10
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            errors.put("password", "signup.error.password");
        } else if (!password.equals(passwordConfirm)) {
            errors.put("passwordConfirm", "signup.error.passwordConfirm");
        }
        if (!errors.containsKey("username") && users.existsByUsername(username)) {
            errors.put("username", "signup.error.taken");
        }
        return errors;
    }

    public static final class SignupException extends RuntimeException {
        private final Map<String, String> errors;
        public SignupException(Map<String, String> errors) { this.errors = errors; }
        public Map<String, String> errors() { return errors; }
    }

    @Transactional
    public AppUser signup(String username, String displayName, String password, String passwordConfirm) {
        Map<String, String> errors = validate(username, displayName, password, passwordConfirm);
        if (!errors.isEmpty()) throw new SignupException(errors);
        try {
            return users.saveAndFlush(new AppUser(username,
                    TextRules.clean(displayName, TextRules.NICKNAME_MIN, TextRules.NICKNAME_MAX),
                    encoder.encode(password)));
        } catch (DataIntegrityViolationException e) { // 동시에 같은 아이디로 가입
            throw new SignupException(Map.of("username", "signup.error.taken"));
        }
    }

    /**
     * 프로필에서 닉네임(표시 이름)을 바꾼다 (UX C3). 규칙은 가입과 같다(2–20자).
     * 이미 만든 방의 닉네임은 그대로 두고, 새로 만들거나 들어가는 방부터 쓰인다.
     * @return 바뀐 계정. 형식이 틀리면 SignupException(displayName)
     */
    @Transactional
    public AppUser rename(Long userId, String displayName) {
        String clean = TextRules.clean(displayName, TextRules.NICKNAME_MIN, TextRules.NICKNAME_MAX);
        if (clean == null) throw new SignupException(Map.of("displayName", "signup.error.displayName"));
        AppUser user = users.findById(userId).orElseThrow(() -> new UsernameNotFoundException("not found"));
        user.rename(clean);
        return user;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return users.findByUsername(username == null ? "" : username)
                .map(AccountPrincipal::new)
                .orElseThrow(() -> new UsernameNotFoundException("not found")); // 메시지는 화면에서 일반화
    }
}
