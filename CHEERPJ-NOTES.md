# CheerpJ integration notes

Official getting-started guide:
https://cheerpj.com/docs/getting-started/Java-applet

Current documented loader URL used by this prototype:
https://cjrtnc.leaningtech.com/5.1/loader.js

The documented flow is:
1. Load the loader script.
2. Call `cheerpjInit()`.
3. Leave the original `<applet>` element and its `archive`, `code`, and `<param>` values in place.

For applets, CheerpJ defaults to Java 8. Do not pass a different runtime version.

CheerpJ requires HTTP(S), and the server hosting the applet must support HTTP Range requests. It cannot run from a `file://` URL.
