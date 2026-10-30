package com.alex.unijourneybackend.modules.user.infrastructure.persistence;

import com.alex.unijourneybackend.modules.user.domain.model.User;

public interface UserTypeMapper<E extends UserJpaEntity, U extends User> {
    Class<E> entityType();
    Class<U> domainType();
    E newEntity();
    U toDomain(E entity);
    void copyInto(U user, E entity);   // internamente: userMapper.copyInto(user.snapshot(), entity) + campi del sottotipo


}
