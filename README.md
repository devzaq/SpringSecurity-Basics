# 1. CSRF - (Cross-Site Request Forgery)

The issue is that the HTTP request from the bank’s website and the request from the evil website are exactly the same.
This means there is no way to reject requests coming from the evil website and allow requests coming from the bank’s
website.To protect against CSRF attacks we need to ensure there is something in the request that the evil site is unable
to provide.

1. [Synchronizer token pattern](https://docs.spring.io/spring-security/site/docs/4.0.4.RELEASE/reference/html/csrf.html)
   ensure that each request requires, in addition to our session cookie, a randomly generated token as an HTTP
   parameter.
2. [Same site cookie](https://www.springcloud.io/post/2022-04/spring-samesite/)
   The SameSite property of a cookie is used to restrict third-party cookies and thus reduce security risks.

## For stateless RestAPI you should disable CSRF

* `SpringBootWebSecurityConfiguration` class securing servlet application & default config for web security this class
  contains
  `defaultSecurityFilterChain` `@bean`

```java

@Bean
SecurityFilterChain defaultSecurityFilterChain(HttpSecurity http) throws Exception {
    http.authorizeHttpRequests((requests) -> ((AuthorizeHttpRequestsConfigurer.AuthorizedUrl) requests.anyRequest()).authenticated());
    http.formLogin(Customizer.withDefaults());
    http.httpBasic(Customizer.withDefaults());
    return (SecurityFilterChain) http.build();
}
```

* Which can be modified to update spring security filter chain

```java

@Bean
SecurityFilterChain defaultSecurityFilterChain(HttpSecurity http) throws Exception {
    http.authorizeHttpRequests((requests) -> ((AuthorizeHttpRequestsConfigurer.AuthorizedUrl) requests.anyRequest()).authenticated());
    http.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
    // http.formLogin(Customizer.withDefaults());
    http.httpBasic(Customizer.withDefaults());
    // WE disabled CSRF by configuring spring security filter chain
    http.csrf(AbstractHttpConfigurer::disable);
    return (SecurityFilterChain) http.build();
}
```

* CSRF is not applicable when session is not involved (if RestAPI is `stateless`) We can `disable csrf` for stateless
  RestAPI. CSRF is tied with the `session cookies`

## How to get `_csrf` token in rest api

```java

@RestController
public class SpringSecurityPlayResource {
    @GetMapping("/csrf-token")
    public CsrfToken retrieveCsrfToken(HttpServletRequest request) {
        return (CsrfToken) request.getAttribute("_csrf");
    }
}
```

The application uses the **Synchronizer Token Pattern** to protect state-changing endpoints (like POST, PUT, DELETE)
from CSRF attacks.

* CSRF token is sent for any post request hence the `/logout` route also contains `_csrf` token as an input field

```html
<input
        name="_csrf"
        type="hidden"
        value="uiY6VsWr3c7fmaqC9PZRLdL9J2qgTyy8gDJcu2ovht8CpSoQjB4Mbv2Y6Kzyr5qzwttlHrCbClOVK0iRuQQ42gtM4rsxk05z"
/>
```

---

## 1. Token Retrieval Endpoint

## CSRF Token Generation for SPA/API

The token is retrieved using a simple **GET** request to the dedicated endpoint. This request must be made before
submitting any state-changing forms or API calls.

| Method | Endpoint      | Description                                            |
|:-------|:--------------|:-------------------------------------------------------|
| `GET`  | `/csrf-token` | Returns the current CSRF token for the active session. |

## The csrf token is sent with the `HEADERS` as:

`X-CSRF-TOKEN: <token-value-retrieveCsrfToken>`

## Why We Need SameSite Cookies

The main reason we need SameSite cookies is to prevent a user's browser from automatically sending sensitive cookies
with requests initiated from a different website.
`server.servlet.session.cookie.same-site=strict`

# 2. CORS - (Cross-Origin Resource Sharing)

In Spring, configuring CORS is essential for allowing web applications (like a separate frontend) to interact with your
REST API. There are two primary configuration scopes: **Global** and **Method-Level**.

---

## 1. Global CORS Configuration (Recommended)

This approach defines a central policy that applies to many or all API endpoints, typically by implementing a *
*`WebMvcConfigurer`** bean.

| Component                        | Brief Detail                                                                                                                                                                    |
|:---------------------------------|:--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| **`WebMvcConfigurer` Bean**      | A configuration class that implements `WebMvcConfigurer` allows you to override the `addCorsMappings(CorsRegistry registry)` method to set up rules for the entire application. |
| **`registry.addMapping("/**")`** | Applies the defined CORS policy to all request paths (`/**`). This path pattern can be narrowed (e.g., `/api/**`) to protect non-API endpoints.                                 |
| **`allowedOrigins()`**           | Specifies the exact origins (domains) allowed to send requests. **Must be explicitly set (not `*`) if credentials are allowed.** Sets the `Access-Control-Allow-Origin` header. |
| **`allowedMethods()`**           | Lists the allowed HTTP methods (e.g., `GET`, `POST`, `PUT`, `DELETE`). It is essential to include the `OPTIONS` method for handling preflight requests.                         |
| **`allowCredentials(true)`**     | Permits the browser to send cookies, HTTP authentication, or client certificates with the cross-origin request.                                                                 |

**Code Example (Illustrative):**

```java

@Configuration
public class CorsConfig implements WebMvcConfigurer {
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins("http://localhost:4200")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600); // Max-age of preflight response cache
    }
}
```

## 2. Method-Level Configuration (Fine-Grained)

This approach uses an annotation to define or override CORS rules for a specific controller or method.
`@CrossOrigin`    Placed on a Controller class to apply a policy to all its methods, or on an individual handler method
to override the class-level or global configuration. Method-level properties take precedence over global properties.

```java

@RestController
@RequestMapping("/users")
@CrossOrigin(origins = "https://default.com") // Class-level default
public class UserController {

    // Overrides class-level origin for this method
    @CrossOrigin(origins = "https://special-admin.com")
    @GetMapping("/admin")
    public String getAdminData() {
        return "Admin access allowed.";
    }

    @GetMapping("/profile") // Inherits default origin from class
    public String getUserProfile() {
        return "User profile data.";
    }
}
```

## 3. Spring Security Integration

If your application uses Spring Security, the framework's own filters will often intercept and block cross-origin
requests before they can reach the MVC layer to get a CORS-enabled response. Therefore, you must explicitly enable the
CORS filter in your security configuration.

`http.cors()`    In the SecurityFilterChain bean, calling .cors() integrates a CorsFilter. By default, this filter will
automatically detect and utilize the configuration provided by your WebMvcConfigurer bean.

```java

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(Customizer.withDefaults()) // 👈 Integrates the CORS configuration
                .csrf(csrf -> csrf.disable()) // CSRF often disabled for stateless APIs
                .authorizeHttpRequests(authorize -> authorize.anyRequest().authenticated());
        // ... other security settings
        return http.build();
    }
}

```

# 3. Storing User Credentials

## 1. In-Memory Authentication

| Type          | Brief Detail                                                                                                               | Use Case                                                                                                                        |
|:--------------|:---------------------------------------------------------------------------------------------------------------------------|:--------------------------------------------------------------------------------------------------------------------------------|
| **In-Memory** | Credentials are stored directly in the application's memory (RAM), usually configured in the security configuration class. | **Development, Testing, or Simple Prototypes.** Not suitable for production as user data is lost when the application restarts. |

**Modern Implementation (Recommended): Explicitly define a PasswordEncoder**

You must define a strong `PasswordEncoder` bean (like `BCryptPasswordEncoder`) and inject it to properly hash the stored
password.

```properties 
# Single user only
spring.security.user.name=jack
spring.security.user.password=dummy
```

or

* Using an `InMemoryUserDetailsManager` to insert multiple users.

```java
// 1. Define the PasswordEncoder bean (in your SecurityConfig or separate @Configuration)
@Bean
public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}

// 2. Use the PasswordEncoder when creating in-memory users
@Bean
public UserDetailsService userDetailsService(PasswordEncoder passwordEncoder) {
    UserDetails user = User.builder() // Replaces User.withDefaultPasswordEncoder()
            .username("user")
//            .password(passwordEncoder.encode("password")) // Password MUST be encoded
            .password("{noop}password")
            .roles("USER")
            .build();

    // You can add more users here if needed

    return new InMemoryUserDetailsManager(user);
}
```

> The `{noop}` prefix in any place where password is read is a special tag used by the
> DelegatingPasswordEncoder. It stands for **"no operation"**, meaning the password should not be encoded or hashed and
> should be treated as plaintext
> for comparison.

## 2. Database (JDBC/JPA) Authentication

| Type              | Brief Detail                                                                                                                                                          | Use Case                                                                                                                             |
|:------------------|:----------------------------------------------------------------------------------------------------------------------------------------------------------------------|:-------------------------------------------------------------------------------------------------------------------------------------|
| **JDBC**          | Uses a standard **SQL database** (MySQL, PostgreSQL, etc.) to store user data. Spring Security provides a default schema and `JdbcUserDetailsManager` for easy setup. | **Standard Production Applications.** Uses existing, established relational databases for persistent, scalable user storage.         |
| **JPA/Hibernate** | Uses an Object-Relational Mapping (ORM) framework (like Hibernate) to manage user entities, typically accessed via a custom `UserDetailsService` implementation.      | **Modern Spring Applications.** Offers better code organization and domain modeling by working with Java objects instead of raw SQL. |

### Using H2-database and JDBC to store user details

* h2 console uses frames, is disabled by spring security add this to `defaultSecurityFilterChain` to view h2-console

> http.headers().frameOptions().sameOrigin();

* To store the user details and authorization details go to `JdbcDaoImpl` class it has location of `users.ddl` which
  contains user schema.

```java
String DEFAULT_USER_SCHEMA_DDL_LOCATION = "org/springframework/security/core/userdetails/jdbc/users.ddl";
* ```

```sql
create table users(username varchar_ignorecase(50) not null primary key,password varchar_ignorecase(500) not null,enabled boolean not null);
create table authorities (username varchar_ignorecase(50) not null,authority varchar_ignorecase(50) not null,constraint fk_authorities_users foreign key(username) references users(username));
create unique index ix_auth_username on authorities (username,authority);
```

* We can directly execute this `users.ddl` schema at the startup of the application without copying.
* When using in memory db like h2 we can create schema at the startup and then later.
* By default, data source is automatically created for us, but we can configure it to execute the `users.ddl` script
  when
  creating the data source.

```java

@Bean
public DataSource dataSource() {
    return new EmbeddedDatabaseBuilder()
            .setType(EmbeddedDatabaseType.H2)
            .addScript(JdbcDaoImpl.DEFAULT_USER_SCHEMA_DDL_LOCATION)
            .build();
}
```

* We can use the above `DataSource` to insert the users into the database using `JdbcUserDetailsManager`

```java
    // For h2 console
@Bean
public UserDetailsService userDetailsService(DataSource dataSource) {
    UserDetails user1 = User.builder()
            .username("user")
            .password("{noop}password")
            .roles(String.valueOf(Roles.USER))
            .build();

    UserDetails user2 = User.withUsername("jack")
            .password("{noop}dummy")
            // user can have multiple roles
            .roles("USER", "ADMIN")
            .build();

    var jdbcUserDetailsManager = new JdbcUserDetailsManager(dataSource);
    jdbcUserDetailsManager.createUser(user1);
    jdbcUserDetailsManager.createUser(user2);

    return jdbcUserDetailsManager;
}
```

## 3. External/Centralized Directory Services

| Type                                             | Brief Detail                                                                                                                                      | Use Case                                                                                                                                                 |
|:-------------------------------------------------|:--------------------------------------------------------------------------------------------------------------------------------------------------|:---------------------------------------------------------------------------------------------------------------------------------------------------------|
| **LDAP (Lightweight Directory Access Protocol)** | Users are authenticated against a dedicated directory server (e.g., OpenLDAP, Active Directory). Spring Security acts as a client to this server. | **Enterprise Environments.** Used when user identity is managed centrally across multiple systems or services.                                           |
| **OAuth2/OIDC**                                  | Authentication and sometimes user data retrieval are delegated to a third-party identity provider (IdP) like Google, Okta, or Keycloak.           | **Single Sign-On (SSO) and Microservices.** Modern, standardized way for user credential storage to be externalized, often using JWTs (JSON Web Tokens). |

---

## Password Storage: The `PasswordEncoder`

Regardless of where the user data is stored, **passwords should never be stored in plaintext**. Spring Security enforces
this via the `PasswordEncoder` interface.

* **`BCryptPasswordEncoder`**: The current recommended standard for password hashing due to its adaptive nature and
  strength.
* **`DelegatingPasswordEncoder`**: Allows passwords to be stored with a prefix indicating which specific algorithm was
  used to hash it (e.g., `{bcrypt}hashedpassword`), simplifying migration between algorithms.

# Others

* [Spring Security without the WebSecurityConfigurerAdapter](https://spring.io/blog/2022/02/21/spring-security-without-the-websecurityconfigureradapter)_
