package com.fredy.clients_service.repository;

import com.fredy.clients_service.entity.ClientType;
import java.util.List;

import com.fredy.clients_service.entity.Client;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClientRepository extends JpaRepository<Client, Long> {

    /** Clientes que podrían ser personas jurídicas mal clasificadas: naturales sin fecha de nacimiento. */
    List<Client> findAllByClientTypeAndBirthDateIsNullOrderByIdAsc(ClientType clientType);

    List<Client> findAllByClientTypeAndBirthDateIsNullAndOfficeIdOrderByIdAsc(
            ClientType clientType, Long officeId);

    List<Client> findAllByOfficeIdOrderByIdAsc(Long officeId);
}
