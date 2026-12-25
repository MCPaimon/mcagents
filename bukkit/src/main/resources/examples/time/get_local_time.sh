#!/bin/bash

# Arguments arrive as JSON on standard input (json=$(cat)), but we don't need them for this tool.
# Print the current date and time
date +"Current server local time: %Y-%m-%d %H:%M:%S %Z"
