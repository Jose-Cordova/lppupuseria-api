package com.devjose.lppupuseria_api.service;

import com.devjose.lppupuseria_api.dto.auth.LoginRequest;
import com.devjose.lppupuseria_api.dto.auth.LoginResponse;
import com.devjose.lppupuseria_api.entities.Usuario;
import com.devjose.lppupuseria_api.interfaces.IAuthService;
import com.devjose.lppupuseria_api.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService implements IAuthService {

    private final AuthenticationManager authenticationManager;
    private final UsuarioRepository usuarioRepository;
    private final JwtService jwtService;

    @Override
    public LoginResponse login(LoginRequest request) {
        String email = request.email().trim();
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.password()));

        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(authentication.getName())
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado."));

        String token = jwtService.generarToken(usuario);
        return new LoginResponse(
                token,
                "Bearer",
                usuario.getEmail(),
                usuario.getNombre(),
                usuario.getRol().name());
    }
}
