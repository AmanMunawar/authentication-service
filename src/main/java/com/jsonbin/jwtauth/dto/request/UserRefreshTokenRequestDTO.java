package com.jsonbin.jwtauth.dto.request;

public class UserRefreshTokenRequestDTO {
    String refreshToken;
    String userID;

    public UserRefreshTokenRequestDTO() {
    }
    public UserRefreshTokenRequestDTO(String refreshToken, String userID) {
        this.refreshToken = refreshToken;
        this.userID = userID;
    }
    public String getUserID() {
        return userID;
    }
    public void setUserID(String userID) {
        this.userID = userID;
    }
    public String getRefreshToken() {
        return refreshToken;
    }
    public void setRefreshToken(String refreshToken) {
        this.refreshToken = refreshToken;
    }
}
