package com.crmimobiliario.application.client;

import com.crmimobiliario.domain.client.Client;
import com.crmimobiliario.infrastructure.persistence.ClientJpaRepository;
import com.crmimobiliario.infrastructure.persistence.UserJpaRepository;
import com.crmimobiliario.security.AuthenticatedUser;
import com.crmimobiliario.shared.CpfCnpjValidator;
import com.crmimobiliario.shared.exception.BusinessException;
import com.crmimobiliario.shared.exception.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ClientService {

    private final ClientJpaRepository clientJpaRepository;
    private final UserJpaRepository userJpaRepository;
    private final ClientMapper clientMapper;

    @Transactional(readOnly = true)
    public List<ClientResponse> listClients(AuthenticatedUser actor) {
        return clientJpaRepository.findAllByTenantId(actor.tenantId()).stream()
                .map(clientMapper::toResponse)
                .toList();
    }

    @Transactional
    public ClientResponse createClient(ClientRequest request, AuthenticatedUser actor) {
        Client client = new Client();
        client.setTenantId(actor.tenantId());
        applyRequest(client, request, actor);
        return clientMapper.toResponse(clientJpaRepository.save(client));
    }

    @Transactional
    public ClientResponse updateClient(UUID id, ClientRequest request, AuthenticatedUser actor) {
        Client client = findOwned(id, actor);
        applyRequest(client, request, actor);
        client.setUpdatedAt(Instant.now());
        return clientMapper.toResponse(clientJpaRepository.save(client));
    }

    @Transactional
    public void deleteClient(UUID id, AuthenticatedUser actor) {
        clientJpaRepository.delete(findOwned(id, actor));
    }

    /** Usado por outros serviços (ex.: LeadService) para validar um clientId antes de vincular. */
    @Transactional(readOnly = true)
    public Client requireOwned(UUID id, AuthenticatedUser actor) {
        return findOwned(id, actor);
    }

    private Client findOwned(UUID id, AuthenticatedUser actor) {
        return clientJpaRepository.findByIdAndTenantId(id, actor.tenantId())
                .orElseThrow(() -> new ResourceNotFoundException("Cliente não encontrado"));
    }

    private void applyRequest(Client client, ClientRequest request, AuthenticatedUser actor) {
        client.setName(request.name());
        client.setEmail(request.email());
        client.setPhone(request.phone());
        if (request.document() != null && !request.document().isBlank()
                && !CpfCnpjValidator.isValid(request.document())) {
            throw new BusinessException("CPF/CNPJ inválido");
        }
        client.setDocument(request.document());

        if (request.favoriteAgentId() != null) {
            userJpaRepository.findByIdAndTenantId(request.favoriteAgentId(), actor.tenantId())
                    .orElseThrow(() -> new BusinessException("Corretor favorito informado não pertence ao seu tenant"));
        }
        client.setFavoriteAgentId(request.favoriteAgentId());
    }
}
