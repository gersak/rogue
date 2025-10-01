(ns gersak.rogue
  "Entry point for the Rogue OIDC Client application.
   This namespace just forwards to the main core namespace."
  (:require
    [gersak.rogue.core]
    [ty.components]))

;; Forward to the actual implementation
(def init gersak.rogue.core/init)
