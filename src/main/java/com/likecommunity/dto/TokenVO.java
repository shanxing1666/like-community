package com.likecommunity.dto;

/**
 * 登录/注册成功后返回的Token信息
 */
public class TokenVO {

    private String accessToken;
    private String refreshToken;
    private String tokenType;
    private long expiresIn;
    private Long userId;
    private String nickname;

    public TokenVO() {}

    public TokenVO(String accessToken, String refreshToken, String tokenType, long expiresIn, Long userId, String nickname) {
        this.accessToken = accessToken;
        this.refreshToken = refreshToken;
        this.tokenType = tokenType;
        this.expiresIn = expiresIn;
        this.userId = userId;
        this.nickname = nickname;
    }

    public static TokenVO of(String accessToken, String refreshToken, long expiresIn,
                              Long userId, String nickname) {
        return new TokenVO(accessToken, refreshToken, "Bearer", expiresIn, userId, nickname);
    }

    public String getAccessToken() { return accessToken; }
    public void setAccessToken(String accessToken) { this.accessToken = accessToken; }
    public String getRefreshToken() { return refreshToken; }
    public void setRefreshToken(String refreshToken) { this.refreshToken = refreshToken; }
    public String getTokenType() { return tokenType; }
    public void setTokenType(String tokenType) { this.tokenType = tokenType; }
    public long getExpiresIn() { return expiresIn; }
    public void setExpiresIn(long expiresIn) { this.expiresIn = expiresIn; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
}
