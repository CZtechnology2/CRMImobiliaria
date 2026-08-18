package com.crmimobiliario.domain.automation;

/** Tipos de node ACTION. WAIT é tratado à parte pelo AutomationEngineProcessor (suspende a execução em vez de executar inline). */
public enum AutomationActionKind {
    CREATE_TASK,
    MOVE_PIPELINE_STAGE,
    ASSIGN_AGENT,
    ADD_TAG,
    SEND_EMAIL,
    SEND_WHATSAPP,
    RUN_AI,
    WEBHOOK,
    WAIT
}
