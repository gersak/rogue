(ns gersak.rogue
  "Entry point for the Rogue OIDC Client application.
   This namespace just forwards to the main core namespace."
  (:require [gersak.rogue.core]))

;; Forward to the actual implementation
(def init gersak.rogue.core/init)
