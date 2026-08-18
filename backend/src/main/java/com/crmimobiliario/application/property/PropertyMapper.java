package com.crmimobiliario.application.property;

import com.crmimobiliario.application.attachment.AttachmentResponse;
import com.crmimobiliario.domain.property.Property;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface PropertyMapper {

    @Mapping(target = "media", source = "media")
    PropertyResponse toResponse(Property property, List<AttachmentResponse> media);
}
