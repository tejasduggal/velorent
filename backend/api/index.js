const { app, connectDb, seedDemoVehicles } = require("../server");

let initPromise = null;

async function ensureInitialized() {
  if (!initPromise) {
    initPromise = connectDb()
      .then(() => seedDemoVehicles())
      .catch((err) => {
        initPromise = null;
        throw err;
      });
  }
  return initPromise;
}

module.exports = async (req, res) => {
  await ensureInitialized();
  return app(req, res);
};
