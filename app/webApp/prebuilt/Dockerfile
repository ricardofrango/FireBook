# The web client's image. GitHub Actions builds the bundle (composeCompatibilityBrowserDistribution, once per
# environment) and `railway up` uploads only this Dockerfile, nginx.conf and the built files (dist/). Railway
# then only copies them into nginx, so its build takes seconds instead of the full Kotlin/Wasm compile.
#
# The API address is compiled into the bundle (-Pfirebook.<env>.apiBaseUrl in the workflow), so each environment
# has its own image. Changing the server address means a new build.
FROM nginx:alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY dist /usr/share/nginx/html

EXPOSE 8080
