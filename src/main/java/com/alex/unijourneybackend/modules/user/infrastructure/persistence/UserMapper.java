package com.alex.unijourneybackend.modules.user.infrastructure.persistence;

import org.mapstruct.AfterMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.ReportingPolicy;

import com.alex.unijourneybackend.modules.user.domain.model.PasswordHistoryEntry;
import com.alex.unijourneybackend.modules.user.domain.model.CredentialsSnapshot;
import com.alex.unijourneybackend.modules.user.domain.model.UserSnapshot;
import com.alex.unijourneybackend.modules.user.domain.valueobject.AccountState;
import com.alex.unijourneybackend.modules.user.domain.valueobject.Address;
import com.alex.unijourneybackend.modules.user.domain.valueobject.PhoneNumber;
import com.alex.unijourneybackend.modules.user.domain.valueobject.TaxCode;
import com.alex.unijourneybackend.modules.user.domain.valueobject.UserId;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.AccountStateEmbeddable;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.AddressEmbeddable;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.PhoneNumberEmbeddable;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.TaxCodeEmbeddable;
import com.alex.unijourneybackend.modules.user.infrastructure.persistence.embeddable.UserIdEmbeddable;

@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.ERROR)
public abstract class UserMapper {

    // =========================
    // JPA -> domain
    // =========================
    public abstract UserSnapshot toSnapshot(UserJpaEntity entity);

    // =========================
    // Domain -> JPA (su entità nuova O già caricata)
    // =========================
    @Mapping(target = "id", ignore = true) // impostato solo alla creazione, vedi completeUser
    @Mapping(target = "credentials", ignore = true)  // gestite a mano, vedi completeUser
    @Mapping(target = "roles", ignore = true)        // set vivo sincronizzato a mano, vedi completeUser
    public abstract void copyInto(UserSnapshot snapshot, @MappingTarget UserJpaEntity entity);

    @Mapping(target = "user", ignore = true)
    @Mapping(target = "passwordHistory", ignore = true)  // sincronizzata a mano, vedi syncHistory
    protected abstract void copyInto(CredentialsSnapshot snapshot, @MappingTarget CredentialsJpaEntity entity);

    // =========================
    // Value object: passano SEMPRE dai costruttori di dominio
    // (qui gira la validazione a ogni lettura)
    // =========================
    protected UserId toDomain(UserIdEmbeddable e) {
        return new UserId(e.id());
    }

    protected UserIdEmbeddable toJpa(UserId id) {
        return new UserIdEmbeddable(id.id());
    }

    protected TaxCode toDomain(TaxCodeEmbeddable e) {
        return new TaxCode(e.value());
    }

    protected TaxCodeEmbeddable toJpa(TaxCode taxCode) {
        return new TaxCodeEmbeddable(taxCode.value());
    }

    protected Address toDomain(AddressEmbeddable e) {
        return new Address(e.street(), e.city(), e.country(), e.zipCode());
    }

    protected AddressEmbeddable toJpa(Address a) {
        return new AddressEmbeddable(a.street(), a.city(), a.country(), a.zipCode());
    }

    protected AccountState toDomain(AccountStateEmbeddable e) {
        return new AccountState(e.enabled(), e.locked(), e.credentialsExpirationDate());
    }

    protected AccountStateEmbeddable toJpa(AccountState s) {
        return new AccountStateEmbeddable(s.isEnabled(), s.isLocked(), s.credentialsExpirationDate());
    }

    protected PhoneNumber toDomain(PhoneNumberEmbeddable e) {
        return e == null ? null : new PhoneNumber(e.value());
    }

    protected PhoneNumberEmbeddable toJpa(PhoneNumber phoneNumber) {
        return phoneNumber == null ? null : new PhoneNumberEmbeddable(phoneNumber.value());
    }

    // =========================
    // Parti non esprimibili con annotazioni
    // =========================
    @AfterMapping
    protected void completeUser(UserSnapshot snapshot, @MappingTarget UserJpaEntity entity) {
        // Hibernate non vuole che si riassegni l'id di un'entità gestita
        if (entity.getId() == null) {
            entity.setId(toJpa(snapshot.id()));
        }

        CredentialsJpaEntity credentials = entity.getCredentials();
        if (credentials == null) {
            credentials = new CredentialsJpaEntity();
            credentials.setUser(entity);
            entity.setCredentials(credentials);
        }
        copyInto(snapshot.credentials(), credentials);

        entity.getRoles().retainAll(snapshot.roles());
        entity.getRoles().addAll(snapshot.roles());

    }

    // Rimuove solo ciò che il dominio ha scartato, aggiunge solo il nuovo
    // (l'hash BCrypt è salato, quindi encodedPassword identifica la riga)
    @AfterMapping
    protected void syncHistory(CredentialsSnapshot snapshot, @MappingTarget CredentialsJpaEntity entity) {
        var current = entity.getPasswordHistory();
        var wanted = snapshot.passwordHistory();

        current.removeIf(h -> wanted.stream().noneMatch(w -> w.encodedPassword().equals(h.getEncodedPassword())));

        for (PasswordHistoryEntry w : wanted) {
            boolean present = current
                .stream()
                .anyMatch(h -> h.getEncodedPassword().equals(w.encodedPassword()));
            if (!present) current.add(new PasswordHistoryJpaEntity(entity, w.encodedPassword(), w.changedAt()));
        }
    }


}
