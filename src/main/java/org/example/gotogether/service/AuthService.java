package org.example.gotogether.service;

import org.example.gotogether.dto.request.LoginRequest;
import org.example.gotogether.dto.request.RegisterRequest;
import org.example.gotogether.dto.response.AuthenticatedUserResponse;
import org.example.gotogether.dto.response.LoginResponse;
import org.example.gotogether.dto.response.MeResponse;
import org.example.gotogether.dto.response.RegisteredUserResponse;
import org.example.gotogether.entity.Driver;
import org.example.gotogether.entity.Passenger;
import org.example.gotogether.entity.User;
import org.example.gotogether.enums.UserRole;
import org.example.gotogether.exception.FieldApiException;
import org.example.gotogether.exception.InvalidCredentialsException;
import org.example.gotogether.exception.ResourceNotFoundException;
import org.example.gotogether.repository.DriverRepository;
import org.example.gotogether.repository.UserRepository;
import org.example.gotogether.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final DriverRepository driverRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            DriverRepository driverRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.driverRepository = driverRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public RegisteredUserResponse register(RegisterRequest request) {
        if (request.role() != UserRole.PASSENGER && request.role() != UserRole.DRIVER) {
            throw new FieldApiException(
                    "role",
                    "Public registration is limited to PASSENGER and DRIVER",
                    HttpStatus.BAD_REQUEST
            );
        }
        if (request.role() == UserRole.DRIVER
                && (request.permisNumber() == null || request.permisNumber().isBlank())) {
            throw new FieldApiException(
                    "permisNumber",
                    "Driver registration requires a permisNumber",
                    HttpStatus.BAD_REQUEST
            );
        }

        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String phone = request.phone().trim();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new FieldApiException("email", "Email is already registered", HttpStatus.CONFLICT);
        }
        if (userRepository.existsByPhone(phone)) {
            throw new FieldApiException("phone", "Phone is already registered", HttpStatus.CONFLICT);
        }
        if (request.role() == UserRole.DRIVER
                && driverRepository.existsByPermisNumber(request.permisNumber().trim())) {
            throw new FieldApiException(
                    "permisNumber",
                    "Permis number is already registered",
                    HttpStatus.CONFLICT
            );
        }

        User user = request.role() == UserRole.DRIVER ? new Driver() : new Passenger();
        user.setName(request.name().trim());
        user.setEmail(email);
        user.setPhone(phone);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(request.role());
        user.setActive(true);
        if (user instanceof Driver driver) {
            driver.setPermisNumber(request.permisNumber().trim());
        }

        return RegisteredUserResponse.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByEmailIgnoreCase(request.email().trim())
                .filter(User::isActive)
                .filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPassword()))
                .orElseThrow(InvalidCredentialsException::new);

        return new LoginResponse(
                jwtService.createToken(user.getId()),
                "Bearer",
                AuthenticatedUserResponse.from(user)
        );
    }

    @Transactional(readOnly = true)
    public MeResponse me(Long userId) {
        User user = userRepository.findById(userId)
                .filter(User::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        return MeResponse.from(user);
    }
}
