package com.crmimobiliario.application.lead;

import java.util.UUID;

/** Referência leve a outra entidade (id + rótulo), usada para exibir vínculos sem carregar o objeto inteiro. */
public record EntityRef(UUID id, String label) {
}
