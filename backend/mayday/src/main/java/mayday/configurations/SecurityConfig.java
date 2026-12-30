package mayday.configurations;


import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import mayday.entities.nguoi.TaiKhoan;
import mayday.repositories.TaiKhoanRepository;
import mayday.repositories.TokenHetHanRepository;
import mayday.security.*;
import mayday.services.JwtService;
import mayday.services.notifications.BusinessNotificationService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.firewall.StrictHttpFirewall;
import tools.jackson.databind.ObjectMapper;

import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Collection;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final String AUTHORITIES_PREFIX = "ROLE_";


    @Value("${mayday.public.key}")
    private RSAPublicKey publicKey;

    @Value("${mayday.private.key}")
    private RSAPrivateKey privateKey;

    private final AccountManager accountManager;
    private final TokenHetHanRepository tokenHetHanRepository;
    private final TaiKhoanRepository taiKhoanRepository;
    private final ObjectMapper objectMapper;
    private final ObjectProvider<JdbcTemplate> jdbcTemplateProvider;
    private final ObjectProvider<BusinessNotificationService> businessNotificationServiceProvider;

    public SecurityConfig(
            AccountManager accountManager,
            TokenHetHanRepository tokenHetHanRepository,
            TaiKhoanRepository taiKhoanRepository,
            ObjectMapper objectMapper,
            ObjectProvider<JdbcTemplate> jdbcTemplateProvider,
            ObjectProvider<BusinessNotificationService> businessNotificationServiceProvider) {
        this.accountManager = accountManager;
        this.tokenHetHanRepository = tokenHetHanRepository;
        this.taiKhoanRepository = taiKhoanRepository;
        this.objectMapper = objectMapper;
        this.jdbcTemplateProvider = jdbcTemplateProvider;
        this.businessNotificationServiceProvider = businessNotificationServiceProvider;
    }


    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) {
        http.csrf(AbstractHttpConfigurer::disable)
                .addFilterBefore(new PhoneAndPasswordAuthenticationFilter(objectMapper, authenticationManager(),
                                                                          loginSuccessHandler()),
                                 UsernamePasswordAuthenticationFilter.class)
//                .addFilterBefore(new BlacklistedTokenFilter(tokenHetHanRepository),
//                                 UsernamePasswordAuthenticationFilter.class
//                )
                .oauth2ResourceServer(
                        oauth2 ->
                                oauth2.jwt(Customizer.withDefaults())
                                        .authenticationEntryPoint(entryPointHandler())
                )
                .addFilterAfter(new BlacklistedTokenFilter(tokenHetHanRepository, jwtDecoder(), taiKhoanRepository), BearerTokenAuthenticationFilter.class)
                .authorizeHttpRequests(
                        request -> request
                                .requestMatchers("/api/v1/auth/login", "/api/auth/login", "/api/auth/change-password").permitAll()
                                .requestMatchers("/api/v1/auth/forgot-password/**", "/api/auth/forgot-password/**").permitAll()
                                .requestMatchers("/api/v1/auth/refresh", "/api/auth/refresh").permitAll()
                                .requestMatchers(HttpMethod.POST, "/api/v1/emergency/red-flag-screening", "/api/emergency/red-flag-screening").permitAll()
                                .requestMatchers("/internal/test-adapter/**").permitAll()
                                .requestMatchers(HttpMethod.POST, "/api/v1/auth/signup", "/api/auth/signup").permitAll()
                                .requestMatchers("/api/v1/auth/admin/**", "/api/admin/**", "/api/v1/admin/**").hasRole("admin")
                                .requestMatchers("/swagger-ui.html", "/v3/api-docs/**", "/swagger-ui/**").permitAll()
                                .anyRequest().authenticated()
                )
                .sessionManagement(
                        session ->
                                session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(
                        exceptions ->
                                exceptions.authenticationEntryPoint(entryPointHandler())
                                        .accessDeniedHandler(new UnauthorizedAccessHandler())
                );
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    public JwtDecoder jwtDecoder() {
        return NimbusJwtDecoder.withPublicKey(publicKey).build();
    }


    @Bean
    public JwtEncoder jwtEncoder() {
        JWK jwk = new RSAKey.Builder(publicKey).privateKey(privateKey).build();
        JWKSource<SecurityContext> jwks = new ImmutableJWKSet<>(new JWKSet(jwk));
        return new NimbusJwtEncoder(jwks);
    }


    @Bean
    public AuthenticationManager authenticationManager() {
        var daoAuthenticationProvider = new DaoAuthenticationProvider(accountManager);
        daoAuthenticationProvider.setHideUserNotFoundExceptions(false);
        // Không bỏ qua UserNotFoundException để phù hợp với slide yêu cầu;
        return new ProviderManager(daoAuthenticationProvider);
    }

    @Bean
    public JwtService jwtService() {
        var service = new JwtService(jwtEncoder());
        service.setBlacklistToken(tokenHetHanRepository);
        return service;
    }

    @Bean
    public LoginSuccessHandler loginSuccessHandler() {
        return new LoginSuccessHandler(
                jwtService(),
                jdbcTemplateProvider.getIfAvailable(),
                businessNotificationServiceProvider.getIfAvailable()
        );
    }

    @Bean
    public Converter<Jwt, Collection<GrantedAuthority>> jwtGrantedAuthoritiesConverter() {
        var converter = new JwtGrantedAuthoritiesConverter();
        converter.setAuthorityPrefix(AUTHORITIES_PREFIX);
        converter.setAuthoritiesClaimName("role");
        return converter;
    }

    @Bean
    public JwtAuthenticationConverter jwtAuthenticationConverter() {
        var converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwtGrantedAuthoritiesConverter());
        return converter;
    }

    @Bean
    public EntryPointHandler entryPointHandler() {
        return new EntryPointHandler();
    }

    @Bean
    public StrictHttpFirewall httpFirewall() {
        StrictHttpFirewall strictHttpFirewall = new StrictHttpFirewall();
        return strictHttpFirewall;
    }


}
