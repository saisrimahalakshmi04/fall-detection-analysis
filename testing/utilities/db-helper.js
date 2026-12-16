const mysql = require('mysql2/promise');
const { config, assertIsolatedEnvironment } = require('../config/env');

async function getTestDbConnection(database = config.db.database) {
  assertIsolatedEnvironment();
  return mysql.createConnection({
    host: config.db.host,
    port: config.db.port,
    user: config.db.user,
    password: config.db.password,
    database,
    multipleStatements: true,
  });
}

async function getAdminConnection() {
  return mysql.createConnection({
    host: config.db.host,
    port: config.db.port,
    user: config.db.user,
    password: config.db.password,
    multipleStatements: true,
  });
}

module.exports = {
  getTestDbConnection,
  getAdminConnection,
};
