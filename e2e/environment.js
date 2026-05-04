const { detox } = require('detox');
const { adapter: jestCircusAdapter } = require('jest-circus');

// Set up Detox environment
jest.setTimeout(120000);

beforeAll(async () => {
  await detox.init();
});

afterAll(async () => {
  await detox.cleanup();
});

beforeEach(async () => {
  await device.reloadReactNative();
});

// Configure Jest to use Circus adapter
jasmine.getEnv().addReporter(jestCircusAdapter);
