package ca.docgix.identity.group;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class PermissionConverter implements AttributeConverter<Permission, String> {

    @Override
    public String convertToDatabaseColumn(Permission permission) {
        return permission == null ? null : permission.getKey();
    }

    @Override
    public Permission convertToEntityAttribute(String key) {
        return key == null ? null : Permission.of(key);
    }
}
