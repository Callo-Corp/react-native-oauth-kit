const path = require("node:path");
const { getDefaultConfig, mergeConfig } = require("@react-native/metro-config");

const libraryRoot = path.resolve(__dirname, "..");
const libraryPackage = require("../package.json");

/**
 * Metro configuration
 * https://reactnative.dev/docs/metro
 *
 * @type {import('@react-native/metro-config').MetroConfig}
 */
const config = {
  watchFolders: [libraryRoot],
  resolver: {
    nodeModulesPaths: [path.resolve(__dirname, "node_modules")],
    disableHierarchicalLookup: true,
    blockList: [
      new RegExp(`^${path.join(libraryRoot, "node_modules")}/.*$`),
      new RegExp(
        `^${path.join(libraryRoot, "example", "node_modules")}/@callo-corp/.*$`,
      ),
    ],
    resolveRequest: (context, moduleName, platform) => {
      if (moduleName === libraryPackage.name) {
        return {
          type: "sourceFile",
          filePath: path.join(libraryRoot, "src", "index.ts"),
        };
      }

      return context.resolveRequest(context, moduleName, platform);
    },
  },
};

module.exports = mergeConfig(getDefaultConfig(__dirname), config);
