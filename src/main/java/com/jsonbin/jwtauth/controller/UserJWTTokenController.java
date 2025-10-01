package com.jsonbin.jwtauth.controller;

import com.jsonbin.jwtauth.componant.JwtUtil;
import com.jsonbin.jwtauth.dto.request.UserLoginRequestDTO;
import com.jsonbin.jwtauth.dto.request.UserLogoutRequestDTO;
import com.jsonbin.jwtauth.dto.request.UserRefreshTokenRequestDTO;
import com.jsonbin.jwtauth.dto.response.UserServiceResponseDTO;
import com.jsonbin.jwtauth.dto.response.UserTokenResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

@RestController
@RequestMapping("/auth")
public class UserJWTTokenController {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private RestTemplate restTemplate;

    @Autowired
    private RedisTemplate<String, String> redisTemplate;

    @Value("${user.service.url}")
    private String userServiceUrl;

    @PostMapping("/token")
    public ResponseEntity<UserTokenResponse> generateToken(@RequestBody UserLoginRequestDTO userDTO) {

        String userUrl = userServiceUrl + userDTO.getUserID();

        UserServiceResponseDTO userServiceResponse;
        UserTokenResponse tokenResponse;

        try {

            userServiceResponse = restTemplate.getForObject(userUrl, UserServiceResponseDTO.class);
            if (userServiceResponse == null) {
                return new ResponseEntity<>(HttpStatus.NOT_FOUND);
            }

            // Generate JWT token
            tokenResponse = jwtUtil.generateToken(userDTO.getUserID());
            // Store refresh token in Redis
            if (tokenResponse != null) {
                redisTemplate.opsForValue().set(
                        userDTO.getUserID(), // key
                        tokenResponse.getRefreshToken() // value
                );
            }
        } catch (org.springframework.web.client.HttpClientErrorException e) {
            return new ResponseEntity<>(HttpStatus.NOT_FOUND);
        } catch (org.springframework.web.client.RestClientException e) {
            return new ResponseEntity<>(HttpStatus.BAD_GATEWAY);
        } catch (Exception e) {
            return new ResponseEntity<>(HttpStatus.INTERNAL_SERVER_ERROR);
        }
        return new ResponseEntity<>(tokenResponse, HttpStatus.OK);
    }

    @PostMapping("/logout")
    public ResponseEntity<String> logoutUser(@RequestBody UserLogoutRequestDTO userLogoutRequestDTO) {

        try {
            Boolean deleted = redisTemplate.delete(userLogoutRequestDTO.getUserID());
            return deleted ? ResponseEntity.ok("User logged out successfully."):
                    ResponseEntity.status(HttpStatus.NOT_FOUND).body("User not found or already logged out.");
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid user ID.");
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Logout failed due to server error");
        }
    }

    @PostMapping("/token/validate")
    public ResponseEntity<String> validate(@RequestParam String token, @RequestParam String userName) {

        try {
            if (!jwtUtil.isTokenExpired(token)) {
                String extractedUsername = jwtUtil.extractUsername(token);
                return extractedUsername.equalsIgnoreCase(userName) ?
                        ResponseEntity.ok(extractedUsername) :
                        ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid Token");
            } else {
                return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid Token");
            }
        } catch (io.jsonwebtoken.SignatureException e) {

            System.out.println("JWT Token Exception : " + e.getMessage());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Invalid Token");
        } catch (io.jsonwebtoken.ExpiredJwtException e) {

            System.out.println("JWT Token Exception : " + e.getMessage());
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Expired Token");
        }
    }

    @PostMapping("/token/refresh")
    public ResponseEntity<String> refreshToken(@RequestBody UserRefreshTokenRequestDTO request) {

        UserTokenResponse response;
        try {
            String storedRefreshToken = redisTemplate.opsForValue().get(request.getUserID());
            if (storedRefreshToken == null) {
                return new ResponseEntity<>("Refreshed Token not found in Redis", HttpStatus.NOT_FOUND);
            }
            if (!storedRefreshToken.equals(request.getRefreshToken())) {
                return new ResponseEntity<>("Refresh token in request is not equal to refresh token in server redis",HttpStatus.UNAUTHORIZED);
            }
            // Generate new access token
            response = jwtUtil.generateToken(request.getUserID());
            return ResponseEntity.ok(response.getAccessToken());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body("Invalid user ID.");
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body("Token refresh failed due to server error");
        }
    }
}
