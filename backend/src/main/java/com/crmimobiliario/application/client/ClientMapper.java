package com.crmimobiliario.application.client;

import com.crmimobiliario.domain.client.Client;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface ClientMapper {

    ClientResponse toResponse(Client client);
}
