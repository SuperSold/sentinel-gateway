package com.mubashir.springbootlearning.entity;

import jakarta.persistence.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String token;

    @Transient
    private transient String presentedToken;

    @Column(nullable = false)
    private LocalDateTime expiryDate;

    @OneToOne
    @JoinColumn(name = "user_id")
    private User user;

    public RefreshToken() {
    }

    public Long getId() {
        return id;
    }

    public String getToken() {
        return presentedToken == null ? token : presentedToken;
    }

    public void setToken(String token) {
        this.token = token;
    }

    public void setPresentedToken(String presentedToken) { this.presentedToken = presentedToken; }

    public String getStoredTokenValue() { return token; }

    public LocalDateTime getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(LocalDateTime expiryDate) {
        this.expiryDate = expiryDate;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }
}
