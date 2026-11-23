const http = require('node:http');
const express = require('express');
const cors = require('cors');
const { Server } = require('socket.io');
const { createDatabase } = require('./db/database');
const { seedDatabase } = require('./db/seed');
const { createApiRouter } = require('./routes/api');

function createApp({ dbPath } = {}) {
  const db = createDatabase(dbPath);
  seedDatabase(db);

  const app = express();
  app.use(cors());
  app.use(express.json({ limit: '2mb' }));

  const httpServer = http.createServer(app);
  const io = new Server(httpServer, {
    cors: { origin: '*' }
  });

  io.on('connection', (socket) => {
    socket.on('join_merchant', () => {
      socket.join('merchant');
    });
    socket.on('join_customer', () => {
      socket.join('customer');
    });
    socket.on('join_order', (orderId) => {
      if (orderId) socket.join(`order:${orderId}`);
    });
  });

  app.use('/api', createApiRouter(db, io));

  return { app, httpServer, io, db };
}

if (require.main === module) {
  const port = Number(process.env.PORT || 3000);
  const { httpServer } = createApp();
  httpServer.listen(port, '0.0.0.0', () => {
    console.log(`BếpViệt D2C Backend listening on http://0.0.0.0:${port}`);
  });
}

module.exports = { createApp };
