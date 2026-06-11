import { ApolloClient, InMemoryCache, HttpLink } from '@apollo/client';

const GATEWAY_BASE_URL = 'http://localhost:8080';

const httpLink = new HttpLink({
  uri: (operation) => {
    const service = operation.getContext().service;
    if (service === 'pagos') {
      return `${GATEWAY_BASE_URL}/pagos/graphql`;
    }
     if (service === 'facturas') {
       return `${GATEWAY_BASE_URL}/facturas/graphql`;
     }
    return `${GATEWAY_BASE_URL}/graphql`;
  },
});

export const apolloClient = new ApolloClient({
  link: httpLink,
  cache: new InMemoryCache(),
});