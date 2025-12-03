1. **Client (Browser / Postman)**
2. **Controller layer**
3. **Service layer**
4. **Security layer (for login & access control)**
5. **Repository & Database (JPA/Hibernate)**

And we’ll track **two flows**:

* ✅ Signup flow (creating a user with a role)
* 🔐 Login + authorization flow (checking user & roles)

---

## 1️⃣ Client Level – what the user does

### 🧾 Signup

* User fills a **signup form** (or sends JSON via Postman), e.g.:

  ```json
  {
    "username": "admin1",
    "email": "admin1@gmail.com",
    "password": "password",
    "role": "ADMIN"
  }
  ```

* Client sends a **POST** request to your backend:

  ```
  POST /auth/signup
  Content-Type: application/json
  ```

### 🔑 Login

* User goes to `/login` (Spring Security default form)
  or some frontend form that posts to `/login`.
* Enters `username` + `password`.
* Browser sends:

  ```
  POST /login
  ```

After this point, **Spring Boot & Spring Security take over.**

---

## 2️⃣ Controller Level – who receives the HTTP request

### 🧾 Signup → `AuthController`

```java
@PostMapping("/auth/signup")
public ResponseEntity<?> signup(@RequestBody SignupRequest request) {
    User created = userService.registerUser(request);
    return ResponseEntity.ok("User registered with username: " + created.getUsername());
}
```

What happens here:

1. Spring receives the HTTP request.
2. It sees URL `/auth/signup` and HTTP method `POST`.
3. It finds `AuthController.signup()` because of `@PostMapping("/signup")`.
4. It **converts JSON** body to your `SignupRequest` object automatically (thanks to Jackson).
5. It calls `userService.registerUser(request)` ← moves to **Service level**.
6. After service returns, controller builds an HTTP response.

---

### 🔐 Login → **no custom controller**

Login request **does not go to your controller**.

* `POST /login` is intercepted by **Spring Security’s filter** (e.g. `UsernamePasswordAuthenticationFilter`), *before* the request has any chance to reach a controller.
* That filter sends the login info to the **AuthenticationManager** (we’ll come there in level 4).

So:

* `/auth/signup` → your controller (`AuthController`)
* `/login` → Spring Security internal filters

---

## 3️⃣ Service Level – business logic

### 🧾 Signup → `UserService.registerUser()`

```java
public User registerUser(SignupRequest request) {

    if (userRepository.existsByUsername(request.getUsername())) {
        throw new RuntimeException("Username already taken");
    }

    if (userRepository.existsByEmail(request.getEmail())) {
        throw new RuntimeException("Email already used");
    }

    User user = new User();
    user.setUsername(request.getUsername());
    user.setEmail(request.getEmail());
    user.setPassword(passwordEncoder.encode(request.getPassword()));

    String roleName = "ROLE_" + request.getRole().toUpperCase();
    Role role = roleRepository.findByName(roleName)
            .orElseThrow(() -> new RuntimeException("Role not found: " + roleName));

    user.getRoles().add(role);

    return userRepository.save(user);
}
```

Step-by-step:

1. **Validation**

   * Check if username already exists (`userRepository.existsByUsername`).
   * Check if email already exists.

2. **Create User entity**

   * Copy data from `SignupRequest` into a new `User` object.
   * Encode password with `passwordEncoder.encode(...)`.
     (This turns `"password"` into a secure hash.)

3. **Find Role entity**

   * Convert role string (like `"ADMIN"`) to DB name `"ROLE_ADMIN"`.
   * Ask `RoleRepository` for that role (`findByName`).

4. **Set role**

   * Add the `Role` to `user.getRoles()` (remember your `@ManyToMany`).

5. **Save to DB**

   * `userRepository.save(user)`
   * This goes through Spring Data JPA → Hibernate → inserts rows into:

     * `users`
     * `users_roles` (join table)

6. **Return User**

   * Service returns saved `User` back to controller.
   * Controller returns a response to the client.

📌 At this point, the user exists in the DB with an encoded password and a role (ADMIN/SELLER/BUYER).

---

## 4️⃣ Security Level – how login & access checks work

This is the interesting part 😊

### 🔐 A. When user logs in (`POST /login`)

1. Browser sends username/password to `/login`.

2. **Spring Security filter chain** intercepts it:

   * Specifically, `UsernamePasswordAuthenticationFilter`.

3. That filter builds a **UsernamePasswordAuthenticationToken** with username + password.

4. It calls the **AuthenticationManager** (you wired it in `SecurityConfig`):

   ```java
   @Bean
   public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
           throws Exception {
       return config.getAuthenticationManager();
   }
   ```

5. AuthenticationManager delegates to `DaoAuthenticationProvider` (configured in `SecurityConfig`):

   ```java
   @Bean
   public DaoAuthenticationProvider authenticationProvider() {
       DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();
       authProvider.setUserDetailsService(userDetailsService);
       authProvider.setPasswordEncoder(passwordEncoder());
       return authProvider;
   }
   ```

   * It knows:

     * **How to load user** → `userDetailsService`
     * **How to check password** → `passwordEncoder`

---

### 🔐 B. Loading the user → `CustomUserDetailsService`

```java
@Override
public UserDetails loadUserByUsername(String username)
        throws UsernameNotFoundException {

    User user = userRepository.findByUsername(username)
            .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

    return new CustomUserDetails(user);
}
```

Step-by-step:

1. `DaoAuthenticationProvider` calls `loadUserByUsername(username)`.
2. It uses `UserRepository.findByUsername`.
3. If user not found → `UsernameNotFoundException`.
4. If found → wrap `User` in `CustomUserDetails`.

Now we’re in your **CustomUserDetails**.

---

### 🔐 C. Adapting User to Spring Security → `CustomUserDetails`

Your class:

```java
public class CustomUserDetails implements UserDetails {

    private final User user;

    public CustomUserDetails(User user) { this.user = user; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return user.getRoles()
                .stream()
                .map(Role::getName)           // e.g. "ROLE_ADMIN"
                .map(SimpleGrantedAuthority::new)
                .collect(Collectors.toSet());
    }

    @Override
    public String getPassword() { return user.getPassword(); }

    @Override
    public String getUsername() { return user.getUsername(); }

    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return true; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return true; }
}
```

What it does:

* `getUsername()` → gives Spring Security the login name.
* `getPassword()` → gives encoded password from DB.
* `getAuthorities()`:

  * Takes user’s roles: `[Role("ROLE_ADMIN"), Role("ROLE_SELLER")]`
  * Maps each to `SimpleGrantedAuthority("ROLE_ADMIN")`, etc.
  * This is what Spring uses to check `hasRole("ADMIN")` etc.
* The 4 boolean methods all return `true` → account is fully active.

Now `DaoAuthenticationProvider` has:

* the stored (encoded) password,
* the authorities (roles),
* the username.

It then:

1. Uses `passwordEncoder.matches(rawPassword, encodedPassword)` to verify.
2. If passwords match → authentication success.
3. It creates an `Authentication` object, with:

   * principal = `CustomUserDetails`
   * authorities = roles
4. That `Authentication` is stored in **SecurityContext** (Session).

From this point, user is **logged in**.

---

### 🔐 D. Authorization – accessing `/admin/hello` etc.

Now user tries:

* `GET /admin/hello`

Here’s what happens:

1. Request goes again through **Spring Security filter chain**.

2. One of the filters (like `FilterSecurityInterceptor`) checks:

   * What URL is being called? `/admin/hello`
   * What rules are configured in `SecurityConfig`?

   In your code:

   ```java
   .requestMatchers("/admin/**").hasRole("ADMIN")
   .requestMatchers("/seller/**").hasRole("SELLER")
   .requestMatchers("/buyer/**").hasRole("BUYER")
   ```

3. It checks user’s authorities from `CustomUserDetails.getAuthorities()`:

   * e.g. `[SimpleGrantedAuthority("ROLE_ADMIN")]`

4. If:

   * URL is `/admin/**`
   * and user has `"ROLE_ADMIN"`

   → access **granted**, controller method runs:

   ```java
   @GetMapping("/hello")
   public String helloAdmin() {
       return "Hello, ADMIN!";
   }
   ```

5. If user **does not** have proper role:

   * it returns **403 Forbidden** (no controller is executed).

So:

* **Authentication** = “Who are you?” (login)
* **Authorization** = “Are you allowed to access this URL?” (roles & config)

---

## 5️⃣ Repository & Database Level – how data is stored

Your repositories:

```java
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
    boolean existsByEmail(String email);
}

public interface RoleRepository extends JpaRepository<Role, Long> {
    Optional<Role> findByName(String name);
}
```

These are interfaces, but **Spring Data JPA generates actual classes at runtime**.

### During signup:

* `existsByUsername` → SELECT query, check if row exists.
* `existsByEmail` → same idea.
* `save(user)` → INSERT/UPDATE user row + join table `users_roles`.

### During login:

* `findByUsername` → SELECT user row + roles via join (because `fetch = EAGER` on roles).

Entities:

* `User` → mapped to table `users`.
* `Role` → mapped to table `roles`.
* `users_roles` → join table storing many-to-many relationship.

---

## 🔁 Putting it ALL together (compact flow)

### 🧾 Signup Flow

1. Client → `POST /auth/signup` with JSON.
2. `AuthController.signup()` receives `SignupRequest`.
3. `UserService.registerUser()`:

   * validates,
   * encodes password,
   * finds `Role`,
   * adds role to `User`,
   * saves via `UserRepository.save`.
4. JPA/Hibernate inserts into `users` and `users_roles`.
5. Response: `User registered...`.

### 🔐 Login + Access Flow

1. Client → `POST /login` with username/password.
2. Spring Security filter chain intercepts.
3. `AuthenticationManager` → `DaoAuthenticationProvider`.
4. `CustomUserDetailsService.loadUserByUsername` → `UserRepository.findByUsername`.
5. Wrap User in `CustomUserDetails`.
6. Password compared via `PasswordEncoder`.
7. If ok → `Authentication` stored in `SecurityContext`.
8. Client → `GET /admin/hello` (or seller/buyer).
9. Spring Security checks rules in `SecurityConfig` and user’s roles.
10. If role matches → controller runs; else 403.

---
---

Below is a **very clear explanation** of what happens **AFTER login** when **any request** is made by:

* ADMIN
* SELLER
* BUYER

Spring Security controls access using **SecurityFilterChain**, and understanding this makes you truly good at Spring Security.

After the explanation, you will get a **full image prompt** to generate a diagram.

---

# 🔥 PART 1 — What happens when a logged-in Admin/Seller/Buyer makes ANY request?

Assume login was successful and Spring stored the authenticated user into:

➡️ **SecurityContext**
➡️ **(tied to HTTP Session)**

Now user is considered *authenticated*.

Let’s say they request:

* `/admin/dashboard`
* or `/seller/products`
* or `/buyer/cart`

The flow ALWAYS goes through:

👉 **SecurityFilterChain → Authentication → Authorization → Controller**

Let’s go step-by-step…

---

# 🧠 PART 2 — SecurityFilterChain steps for EVERY request

### 🎯 The SecurityFilterChain runs on **EVERY incoming request**.

This includes:

* GET /admin/hello
* GET /seller/products
* GET /buyer/profile

Let’s see how the chain works…

---

# 🔍 The Actual Filters Involved (Simplified)

1. **SecurityContextPersistenceFilter**

   * Loads the current user (Authentication object) from session
   * Places it into **SecurityContextHolder**

2. **UsernamePasswordAuthenticationFilter**

   * Handles login (`POST /login`)
   * For normal requests, it **does nothing** (because you're already logged in)

3. **AnonymousAuthenticationFilter**

   * If no user found, it creates an anonymous user
   * But since you're already authenticated, this is skipped

4. **FilterSecurityInterceptor** ⭐ MOST IMPORTANT

   * This is where authorization happens
   * It checks your URL and your roles
   * Looks at your `SimpleGrantedAuthority` list from `CustomUserDetails`

---

# 🧠 PART 3 — How Authorization Decision Happens Inside FilterSecurityInterceptor

Let’s imagine a SELLER tries to access:

```
GET /admin/dashboard
```

Here’s what FilterSecurityInterceptor does:

### 1️⃣ Determine required roles

Spring Security checks your rules from `SecurityConfig`:

```java
.requestMatchers("/admin/**").hasRole("ADMIN")
.requestMatchers("/seller/**").hasRole("SELLER")
.requestMatchers("/buyer/**").hasRole("BUYER")
```

So:

* `/admin/**` requires **ROLE_ADMIN**
* `/seller/**` requires **ROLE_SELLER**
* `/buyer/**` requires **ROLE_BUYER**

### 2️⃣ Get user's authorities

From CustomUserDetails:

```java
.getAuthorities()
= Set<SimpleGrantedAuthority>
= ["ROLE_SELLER"]
```

### 3️⃣ Compare required role vs user roles

**Does user have ROLE_ADMIN?**

* Seller user roles = ["ROLE_SELLER"]
* Required = ["ROLE_ADMIN"]
* ❌ NO → request is **denied**

### 4️⃣ Generate response

* If missing permission → return **403 Forbidden**

---

# 🤝 PART 4 — If roles match → controller is executed

Example:

A BUYER accessing `/buyer/order-history`:

* Required: ROLE_BUYER
* User roles: ROLE_BUYER
* ✔ Match → controller executes

Flow becomes:

```
SecurityContext → FilterSecurityInterceptor → Controller → Service → DB → Response
```

---

# 🤯 FULL INTERNAL FLOW (VERY CLEAR)

Let’s say ADMIN calls `/admin/reports`.

### STEP 0

User is logged in and stored in session (SecurityContext).

### STEP 1

Request comes in → SecurityFilterChain begins

### STEP 2

**SecurityContextPersistenceFilter**

* Loads Authentication from session
* Example:

  * username: admin1
  * authorities: [ROLE_ADMIN]

### STEP 3

**UsernamePasswordAuthenticationFilter**

* Not login request → ignores

### STEP 4

**Authentication still available from session**

* User is authenticated

### STEP 5

**FilterSecurityInterceptor (authorization)**

* Checks request URL: `/admin/reports`
* Required role: `ROLE_ADMIN`
* User roles: `[ROLE_ADMIN]`
* ✔ Allows access

### STEP 6

**Controller executes**

* `AdminController.reports()`

### STEP 7

Controller → Service → Repository → DB

### STEP 8

Response returned to client.

---

# 🧩 PART 5 — SUPER SIMPLE VISUAL SUMMARY

```
Client → SecurityFilterChain
        → Authentication loaded from session
        → Authorization check (FilterSecurityInterceptor)
        → Controller method (if roles match)
        → Service → DB
        → Response
```
