package com.crmimobiliario.security;

import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Envelopa a requisição bufferizando o corpo inteiro em memória logo na
 * construção, para permitir lê-lo mais de uma vez — necessário porque
 * {@code RateLimitFilter} precisa espiar o campo {@code email} do corpo de
 * login (para a cota "por e-mail") antes do corpo chegar ao controller, e o
 * {@link jakarta.servlet.ServletInputStream} original só pode ser consumido
 * uma vez. Uso restrito a corpos pequenos (payload de login) — nunca usar em
 * rotas com corpo grande (upload de arquivo, etc.).
 */
class CachedBodyHttpServletRequest extends HttpServletRequestWrapper {

    private final byte[] cachedBody;

    CachedBodyHttpServletRequest(HttpServletRequest request) throws IOException {
        super(request);
        this.cachedBody = request.getInputStream().readAllBytes();
    }

    byte[] getCachedBody() {
        return cachedBody;
    }

    @Override
    public ServletInputStream getInputStream() {
        return new CachedBodyServletInputStream(cachedBody);
    }

    @Override
    public BufferedReader getReader() {
        return new BufferedReader(new InputStreamReader(getInputStream(), StandardCharsets.UTF_8));
    }

    private static class CachedBodyServletInputStream extends ServletInputStream {
        private final ByteArrayInputStream buffer;

        CachedBodyServletInputStream(byte[] body) {
            this.buffer = new ByteArrayInputStream(body);
        }

        @Override
        public boolean isFinished() {
            return buffer.available() == 0;
        }

        @Override
        public boolean isReady() {
            return true;
        }

        @Override
        public void setReadListener(ReadListener readListener) {
            throw new UnsupportedOperationException("Leitura assíncrona não é usada nesta aplicação");
        }

        @Override
        public int read() {
            return buffer.read();
        }
    }
}
