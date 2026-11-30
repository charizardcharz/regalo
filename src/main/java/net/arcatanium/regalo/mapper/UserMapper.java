package net.arcatanium.regalo.mapper;

import net.arcatanium.regalo.model.User;
import net.arcatanium.regalo.model.jpa.UserEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;


@Mapper(componentModel = "spring", uses = WishlistMapper.class)
public interface UserMapper {
    UserMapper INSTANCE = Mappers.getMapper(UserMapper.class);

    @Mapping(target = "wishlists", source = "wishlistEntityList")
    User entityToModel (UserEntity userEntity);

    @Mapping(target = "wishlistEntityList", source = "wishlists")
    @Mapping(target = "email", ignore = true)
    @Mapping(target = "firstName", ignore = true)
    @Mapping(target = "lastName", ignore = true)
    @Mapping(target = "preferredName", ignore = true)
    @Mapping(target = "username", ignore = true)
    @Mapping(target = "passwordHash", ignore = true)
    @Mapping(target = "role", ignore = true)
    @Mapping(target = "enabled", ignore = true)
    UserEntity modelToEntity (User user);
}
