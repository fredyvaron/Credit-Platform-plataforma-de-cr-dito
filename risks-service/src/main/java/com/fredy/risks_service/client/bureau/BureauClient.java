package com.fredy.risks_service.client.bureau;

/** Puerto de consulta a buró de crédito; la implementación se elige con app.bureau.provider. */
public interface BureauClient {
    BureauReport fetch(String documentNumber);
}
