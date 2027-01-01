package com.itxinfei.callcenter.aster.support.crypto;

import org.apache.ibatis.type.BaseTypeHandler;
import org.apache.ibatis.type.JdbcType;
import org.apache.ibatis.type.MappedTypes;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * 模型 api_key 的透明加解密 TypeHandler：写入加密、读取解密，业务代码拿到的始终是明文。
 *
 * <p>存量明文读取时按原值返回，下次保存自动转密文，因此不需要停机洗数据。</p>
 *
 * @author itxinfei（心飞为你飞）
 */
@MappedTypes(String.class)
public class ApiKeyTypeHandler extends BaseTypeHandler<String> {

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, String parameter, JdbcType jdbcType)
            throws SQLException {
        ps.setString(i, SecretCipher.encrypt(parameter));
    }

    @Override
    public String getNullableResult(ResultSet rs, String columnName) throws SQLException {
        return SecretCipher.decrypt(rs.getString(columnName));
    }

    @Override
    public String getNullableResult(ResultSet rs, int columnIndex) throws SQLException {
        return SecretCipher.decrypt(rs.getString(columnIndex));
    }

    @Override
    public String getNullableResult(CallableStatement cs, int columnIndex) throws SQLException {
        return SecretCipher.decrypt(cs.getString(columnIndex));
    }
}
