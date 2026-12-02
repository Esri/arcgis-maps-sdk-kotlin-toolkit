# Authentication Microapp

The Authentication Microapp demonstrates the use of the `Authenticator` component, which can also be used as a platform for experimenting with authentication related API. For more information on the `Authenticator` component and how it works, see the [Readme](../../toolkit/authentication/README.md).

![](screenshot.png)

## Usage

On startup, enter a portal URL in the text field. Upon pressing the "Load" button, a portal will be created and loaded. If the portal is secured, it may potentially issue an authentication challenge.
If the portal is successfully loaded, the info screen below will display the portal info JSON, otherwise it will display the loading error. 

The "Use OAuth" checkbox controls whether the `Authenticator` will use OAuth to load the `Portal`.
The "Sign out" button clears any saved credentials. If there are any Identity-Aware-Proxy (IAP) credentials, this will launch a browser page to invalidate the IAP session.

To use OAuth, set `oAuthClientId` and `oAuthRedirectUri` in `AuthenticationAppViewModel` to match the portal's registration. Update the redirect scheme and host in `AndroidManifest.xml` to match the redirect URI.

```kotlin
private val oAuthClientId = "<your-client-id>"
private val oAuthRedirectUri = "my-ags-app://auth"
```


