(ns rogue
  "Rogue - Authentication, GraphQL, and Transport library.
   
   A clean, generic library for:
   - OIDC/JWT authentication
   - GraphQL query building
   - HTTP transport with token management"
  (:require
    [rogue.auth.jwt :as jwt]
    [rogue.auth.oidc :as oidc]
    [rogue.graphql :as graphql]
    [rogue.transport :as transport]))

;; Re-export public API
(def init! oidc/init!)
(def sign-in-redirect! oidc/signin-redirect!)
(def sign-in-silent! oidc/signin-silent!)
(def sign-out-redirect! oidc/signout-redirect!)
(def get-user oidc/get-user)
(def handle-callback! oidc/handle-callback!)

;; JWT utilities
(def decode-token jwt/decode-token)
(def extract-access jwt/extract-access)
(def process-user-token jwt/process-user-token)

;; GraphQL query builders
(def queries graphql/queries)
(def mutations graphql/mutations)
(def ->graphql graphql/->graphql)

;; Transport layer
(def set-endpoint! transport/set-endpoint!)
(def query! transport/query!)
(def mutate! transport/mutate!)
