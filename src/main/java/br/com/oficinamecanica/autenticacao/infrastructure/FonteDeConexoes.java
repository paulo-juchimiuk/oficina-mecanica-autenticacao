package br.com.oficinamecanica.autenticacao.infrastructure;

import java.sql.Connection;
import java.sql.SQLException;

@FunctionalInterface
interface FonteDeConexoes {

    Connection abrir() throws SQLException;
}
